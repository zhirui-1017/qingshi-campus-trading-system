package com.qingshi.item.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qingshi.auth.domain.AuthStatus;
import com.qingshi.auth.domain.UserRole;
import com.qingshi.auth.exception.AuthForbiddenException;
import com.qingshi.auth.exception.UnauthorizedException;
import com.qingshi.common.BusinessException;
import com.qingshi.common.PageResult;
import com.qingshi.item.domain.DeliveryMethod;
import com.qingshi.item.dto.CreateItemRequest;
import com.qingshi.item.dto.ItemDTO;
import com.qingshi.item.dto.ItemDetailDTO;
import com.qingshi.item.dto.ItemRejectRequest;
import com.qingshi.item.dto.ItemSearchRequest;
import com.qingshi.item.dto.UpdateItemRequest;
import com.qingshi.item.entity.Campus;
import com.qingshi.item.entity.Category;
import com.qingshi.item.entity.Item;
import com.qingshi.item.entity.ItemStatus;
import com.qingshi.item.mapper.CampusMapper;
import com.qingshi.item.mapper.CategoryMapper;
import com.qingshi.item.mapper.ItemMapper;
import com.qingshi.user.domain.CreditLevel;
import com.qingshi.user.entity.User;
import com.qingshi.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ItemService {

    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_IMAGES = 9;
    private static final int RELATED_ITEM_LIMIT = 4;
    private static final String AUDIT_PENDING = "PENDING";
    private static final String AUDIT_APPROVED = "APPROVED";
    private static final String AUDIT_REJECTED = "REJECTED";
    private static final String RISK_WARNING =
            "请优先选择校内公共场所当面验货交易，不要脱离平台沟通或提前向陌生账户转账。";
    private static final String IMAGE_URL_PATTERN = "^(https?://.+|/uploads/items/[A-Za-z0-9._-]+)$";

    private static final Set<ItemStatus> EDITABLE_STATUSES = EnumSet.of(
            ItemStatus.DRAFT,
            ItemStatus.PENDING,
            ItemStatus.REJECTED,
            ItemStatus.ON_SALE,
            ItemStatus.OFF_SHELF
    );

    private static final Set<ItemStatus> OFF_SHELF_ALLOWED_STATUSES = EnumSet.of(
            ItemStatus.DRAFT,
            ItemStatus.PENDING,
            ItemStatus.ON_SALE,
            ItemStatus.OFF_SHELF
    );

    private static final Set<ItemStatus> REFINABLE_STATUSES = EnumSet.of(
            ItemStatus.DRAFT,
            ItemStatus.PENDING,
            ItemStatus.REJECTED
    );

    private final ItemMapper itemMapper;
    private final CategoryMapper categoryMapper;
    private final CampusMapper campusMapper;
    private final UserMapper userMapper;
    private final ObjectMapper objectMapper;
    private final ItemContentSafetyService contentSafetyService;
    private final ItemAuditPolicy auditPolicy;
    private final SearchHistoryService searchHistoryService;

    @Transactional
    public ItemDTO create(User currentUser, CreateItemRequest request) {
        requireVerified(currentUser);
        validatePrice(request.getPrice());
        validateOriginalPrice(request.getOriginalPrice());
        validateCategory(request.getCategoryId());
        validateCampus(request.getCampusId());
        String deliveryMethod = normalizeDeliveryMethod(request.getDeliveryMethod());

        Item item = new Item();
        item.setSellerId(currentUser.getId());
        item.setCategoryId(request.getCategoryId());
        item.setCampusId(request.getCampusId());
        item.setTitle(normalizeRequiredText(request.getTitle(), "标题", 128));
        item.setDescription(normalizeRequiredText(request.getDescription(), "描述", 5000));
        item.setItemCondition(normalizeRequiredText(request.getCondition(), "成色", 32));
        item.setPrice(request.getPrice());
        item.setOriginalPrice(request.getOriginalPrice());
        item.setImageUrls(serializeImages(request.getImages()));
        item.setDeliveryMethod(deliveryMethod);
        item.setViewCount(0);
        applySubmissionState(item);

        itemMapper.insert(item);
        return toDto(selectFresh(item.getId(), item));
    }

    @Transactional
    public ItemDTO update(User currentUser, Long id, UpdateItemRequest request) {
        requireVerified(currentUser);
        Item existing = getExistingItem(id);
        requireOwner(existing, currentUser);
        assertEditable(existing.getStatus());

        Item update = new Item();
        update.setId(id);
        boolean changed = false;

        if (request.getTitle() != null) {
            update.setTitle(normalizeRequiredText(request.getTitle(), "标题", 128));
            changed = true;
        }
        if (request.getDescription() != null) {
            update.setDescription(normalizeRequiredText(request.getDescription(), "描述", 5000));
            changed = true;
        }
        if (request.getPrice() != null) {
            validatePrice(request.getPrice());
            update.setPrice(request.getPrice());
            changed = true;
        }
        if (request.getOriginalPrice() != null) {
            validateOriginalPrice(request.getOriginalPrice());
            update.setOriginalPrice(request.getOriginalPrice());
            changed = true;
        }
        if (request.getCondition() != null) {
            update.setItemCondition(normalizeRequiredText(request.getCondition(), "成色", 32));
            changed = true;
        }
        if (request.getCategoryId() != null) {
            validateCategory(request.getCategoryId());
            update.setCategoryId(request.getCategoryId());
            changed = true;
        }
        if (request.getCampusId() != null) {
            validateCampus(request.getCampusId());
            update.setCampusId(request.getCampusId());
            changed = true;
        }
        if (request.getDeliveryMethod() != null) {
            update.setDeliveryMethod(normalizeDeliveryMethod(request.getDeliveryMethod()));
            changed = true;
        }
        if (request.getImages() != null) {
            update.setImageUrls(serializeImages(request.getImages()));
            changed = true;
        }

        if (!changed) {
            throw new BusinessException(400, "没有需要更新的商品信息");
        }

        itemMapper.updateById(update);

        Item candidate = copyItem(existing);
        applyUpdate(candidate, update);
        if (REFINABLE_STATUSES.contains(existing.getStatus())) {
            applySubmissionState(candidate);
            persistAuditState(candidate);
        }
        return toDto(selectFresh(id, candidate));
    }

    @Transactional
    public ItemDTO resubmit(User currentUser, Long id) {
        requireVerified(currentUser);
        Item existing = getExistingItem(id);
        requireOwner(existing, currentUser);
        if (!ItemStatus.REJECTED.equals(existing.getStatus())) {
            throw new BusinessException(409, "只有审核驳回的商品可以重新提交");
        }

        Item candidate = copyItem(existing);
        applySubmissionState(candidate);
        persistAuditState(candidate);
        return toDto(selectFresh(id, candidate));
    }

    @Transactional
    public ItemDTO offShelf(User currentUser, Long id) {
        Item existing = getExistingItem(id);
        requireOwner(existing, currentUser);

        if (ItemStatus.OFF_SHELF.equals(existing.getStatus())) {
            return toDto(existing);
        }
        if (!OFF_SHELF_ALLOWED_STATUSES.contains(existing.getStatus())) {
            throw new BusinessException(409, "当前商品状态不允许下架");
        }

        Item update = new Item();
        update.setId(id);
        update.setStatus(ItemStatus.OFF_SHELF);
        itemMapper.updateById(update);

        Item fallback = copyItem(existing);
        fallback.setStatus(ItemStatus.OFF_SHELF);
        return toDto(selectFresh(id, fallback));
    }

    @Transactional
    public ItemDTO onShelf(User currentUser, Long id) {
        requireVerified(currentUser);
        Item existing = getExistingItem(id);
        requireOwner(existing, currentUser);

        if (!ItemStatus.OFF_SHELF.equals(existing.getStatus())) {
            throw new BusinessException(409, "只有已下架商品可以重新上架");
        }

        Item candidate = copyItem(existing);
        applySubmissionState(candidate);
        persistAuditState(candidate);
        return toDto(selectFresh(id, candidate));
    }

    public PageResult<ItemDTO> listMyItems(User currentUser, String status, Integer page, Integer size) {
        requireAuthenticated(currentUser);
        ItemStatus itemStatus = parseStatus(status);
        int pageNumber = normalizePage(page);
        int pageSize = normalizeSize(size);

        LambdaQueryWrapper<Item> query = new LambdaQueryWrapper<>();
        query.eq(Item::getSellerId, currentUser.getId());
        if (itemStatus != null) {
            query.eq(Item::getStatus, itemStatus);
        }
        query.orderByDesc(Item::getCreatedAt).orderByDesc(Item::getId);

        return queryPage(pageNumber, pageSize, query);
    }

    public PageResult<ItemDTO> listPendingAudit(User currentUser, Integer page, Integer size) {
        requireAdmin(currentUser);
        int pageNumber = normalizePage(page);
        int pageSize = normalizeSize(size);

        LambdaQueryWrapper<Item> query = new LambdaQueryWrapper<>();
        query.eq(Item::getStatus, ItemStatus.PENDING)
                .orderByAsc(Item::getUpdatedAt)
                .orderByAsc(Item::getId);
        return queryPage(pageNumber, pageSize, query);
    }

    @Transactional
    public ItemDTO approve(User currentUser, Long id) {
        requireAdmin(currentUser);
        Item existing = getExistingItem(id);
        if (!ItemStatus.PENDING.equals(existing.getStatus())) {
            throw new BusinessException(409, "只有待审核商品可以通过审核");
        }

        Item candidate = copyItem(existing);
        candidate.setStatus(ItemStatus.ON_SALE);
        candidate.setAuditStatus(AUDIT_APPROVED);
        candidate.setRejectReason(null);
        candidate.setReviewerId(currentUser.getId());
        candidate.setReviewedAt(LocalDateTime.now());
        persistAuditState(candidate);
        return toDto(selectFresh(id, candidate));
    }

    @Transactional
    public ItemDTO reject(User currentUser, Long id, ItemRejectRequest request) {
        requireAdmin(currentUser);
        Item existing = getExistingItem(id);
        if (!ItemStatus.PENDING.equals(existing.getStatus())) {
            throw new BusinessException(409, "只有待审核商品可以驳回");
        }
        String reason = normalizeBasicText(request.getReason(), "驳回原因", 512);

        Item candidate = copyItem(existing);
        candidate.setStatus(ItemStatus.REJECTED);
        candidate.setAuditStatus(AUDIT_REJECTED);
        candidate.setRejectReason(reason);
        candidate.setReviewerId(currentUser.getId());
        candidate.setReviewedAt(LocalDateTime.now());
        persistAuditState(candidate);
        return toDto(selectFresh(id, candidate));
    }

    @Transactional
    public ItemDTO takedown(User currentUser, Long id, ItemRejectRequest request) {
        requireAdmin(currentUser);
        Item existing = getExistingItem(id);
        if (!ItemStatus.ON_SALE.equals(existing.getStatus())
                && !ItemStatus.RESERVED.equals(existing.getStatus())) {
            throw new BusinessException(409, "只有已上架或被订单占用的商品可以违规下架");
        }
        String reason = normalizeBasicText(request.getReason(), "下架原因", 512);

        Item candidate = copyItem(existing);
        candidate.setStatus(ItemStatus.VIOLATION);
        candidate.setAuditStatus(AUDIT_REJECTED);
        candidate.setRejectReason(reason);
        candidate.setReviewerId(currentUser.getId());
        candidate.setReviewedAt(LocalDateTime.now());
        persistAuditState(candidate);
        return toDto(selectFresh(id, candidate));
    }

    public PageResult<ItemDTO> search(User currentUser, ItemSearchRequest request) {
        int pageNumber = normalizePage(request.getPage());
        int pageSize = normalizeSize(request.getSize());
        validatePriceRange(request.getMinPrice(), request.getMaxPrice());

        String rawKeyword = trimToNull(request.getKeyword());
        String keyword = escapeLike(rawKeyword);
        String condition = trimToNull(request.getCondition());
        String deliveryMethod = trimToNull(request.getDeliveryMethod());
        if (deliveryMethod != null) {
            deliveryMethod = normalizeDeliveryMethod(deliveryMethod);
        }
        String sort = normalizeSort(request.getSort());
        Long currentCampusId = currentUser == null ? null : currentUser.getCampusId();

        Page<Item> pageRequest = new Page<>(pageNumber, pageSize);
        Page<Item> pageResult = itemMapper.searchOnSale(
                pageRequest,
                keyword,
                request.getCategoryId(),
                request.getCampusId(),
                request.getMinPrice(),
                request.getMaxPrice(),
                condition,
                deliveryMethod,
                currentCampusId,
                sort
        );

        if (pageResult == null) {
            return PageResult.of(List.of(), 0, pageNumber, pageSize);
        }
        List<Item> safeRecords = pageResult.getRecords() == null ? List.of() : pageResult.getRecords();
        List<ItemDTO> dtoRecords = safeRecords.stream().map(this::toDto).toList();

        if (currentUser != null && rawKeyword != null) {
            searchHistoryService.record(currentUser, rawKeyword);
        }
        return PageResult.of(
                dtoRecords,
                pageResult.getTotal(),
                pageResult.getCurrent() > 0 ? pageResult.getCurrent() : pageNumber,
                pageResult.getSize() > 0 ? pageResult.getSize() : pageSize
        );
    }

    @Transactional
    public ItemDetailDTO getDetail(User currentUser, Long id) {
        Item item = getExistingItem(id);
        if (!ItemStatus.ON_SALE.equals(item.getStatus()) && !canManage(currentUser, item)) {
            throw new AuthForbiddenException("该商品当前不可查看");
        }

        if (ItemStatus.ON_SALE.equals(item.getStatus())) {
            itemMapper.incrementViewCount(id);
            int viewCount = item.getViewCount() == null ? 1 : item.getViewCount() + 1;
            item.setViewCount(viewCount);
        }

        User seller = userMapper.selectById(item.getSellerId());
        ItemDetailDTO dto = new ItemDetailDTO();
        fillDto(dto, item);
        if (seller != null) {
            dto.setSellerNickname(seller.getNickname());
            dto.setSellerAuthStatus(seller.getAuthStatus());
            dto.setSellerCertified(AuthStatus.VERIFIED.equals(seller.getAuthStatus()));
            dto.setSellerCreditScore(seller.getCreditScore());
            CreditLevel creditLevel = CreditLevel.fromScore(seller.getCreditScore());
            dto.setSellerCreditLevel(creditLevel.name());
            dto.setSellerCreditLevelLabel(creditLevel.getLabel());
        }

        Long currentCampusId = currentUser == null ? null : currentUser.getCampusId();
        List<Item> related = itemMapper.selectRelated(id, item.getCategoryId(), currentCampusId, RELATED_ITEM_LIMIT);
        dto.setRelatedItems(related == null ? List.of() : related.stream().map(this::toDto).toList());
        dto.setRiskWarning(RISK_WARNING);
        return dto;
    }

    private PageResult<ItemDTO> queryPage(int pageNumber, int pageSize, LambdaQueryWrapper<Item> query) {
        Page<Item> pageRequest = new Page<>(pageNumber, pageSize);
        Page<Item> pageResult = itemMapper.selectPage(pageRequest, query);
        if (pageResult == null) {
            return PageResult.of(List.of(), 0, pageNumber, pageSize);
        }

        List<Item> records = pageResult.getRecords() == null ? List.of() : pageResult.getRecords();
        List<ItemDTO> dtoRecords = records.stream().map(this::toDto).toList();
        return PageResult.of(
                dtoRecords,
                pageResult.getTotal(),
                pageResult.getCurrent() > 0 ? pageResult.getCurrent() : pageNumber,
                pageResult.getSize() > 0 ? pageResult.getSize() : pageSize
        );
    }

    private void applySubmissionState(Item item) {
        boolean autoApproved = auditPolicy.shouldAutoApprove(item);
        item.setStatus(autoApproved ? ItemStatus.ON_SALE : ItemStatus.PENDING);
        item.setAuditStatus(autoApproved ? AUDIT_APPROVED : AUDIT_PENDING);
        item.setRejectReason(null);
        item.setReviewerId(null);
        item.setReviewedAt(autoApproved ? LocalDateTime.now() : null);
    }

    private void persistAuditState(Item item) {
        itemMapper.updateAuditState(
                item.getId(),
                item.getStatus(),
                item.getAuditStatus(),
                item.getRejectReason(),
                item.getReviewerId(),
                item.getReviewedAt()
        );
    }

    private void assertEditable(ItemStatus status) {
        if (!EDITABLE_STATUSES.contains(status)) {
            throw new BusinessException(409, "当前商品状态不允许编辑");
        }
    }

    private void validateCategory(Long categoryId) {
        Category category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new BusinessException(404, "商品分类不存在");
        }
        if (!"ENABLED".equalsIgnoreCase(category.getStatus())) {
            throw new BusinessException(400, "商品分类已停用");
        }
    }

    private void validateCampus(Long campusId) {
        Campus campus = campusMapper.selectById(campusId);
        if (campus == null) {
            throw new BusinessException(404, "校区不存在");
        }
        if (!"ENABLED".equalsIgnoreCase(campus.getStatus())) {
            throw new BusinessException(400, "校区已停用");
        }
    }

    private String normalizeDeliveryMethod(String deliveryMethod) {
        String normalized = trimToNull(deliveryMethod);
        if (normalized == null) {
            throw new BusinessException(400, "交付方式不能为空");
        }
        normalized = normalized.toUpperCase(Locale.ROOT);
        if (!DeliveryMethod.isValidCode(normalized)) {
            throw new BusinessException(400, "不支持的交付方式");
        }
        return normalized;
    }

    private void validatePrice(BigDecimal price) {
        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(400, "价格必须大于 0");
        }
    }

    private void validateOriginalPrice(BigDecimal originalPrice) {
        if (originalPrice != null && originalPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(400, "原价不能小于 0");
        }
    }

    private void validatePriceRange(BigDecimal minPrice, BigDecimal maxPrice) {
        if (minPrice != null && minPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(400, "最低价格不能小于 0");
        }
        if (maxPrice != null && maxPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(400, "最高价格不能小于 0");
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new BusinessException(400, "最低价格不能高于最高价格");
        }
    }

    private String normalizeRequiredText(String value, String fieldName, int maxLength) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            throw new BusinessException(400, fieldName + "不能为空");
        }
        if (normalized.length() > maxLength) {
            throw new BusinessException(400, fieldName + "不能超过 " + maxLength + " 个字符");
        }
        contentSafetyService.assertProductText(normalized, fieldName);
        return normalized;
    }

    private String normalizeBasicText(String value, String fieldName, int maxLength) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            throw new BusinessException(400, fieldName + "不能为空");
        }
        if (normalized.length() > maxLength) {
            throw new BusinessException(400, fieldName + "不能超过 " + maxLength + " 个字符");
        }
        contentSafetyService.assertBasicSafeText(normalized, fieldName);
        return normalized;
    }

    private List<String> normalizeImages(List<String> images) {
        if (images == null || images.isEmpty()) {
            throw new BusinessException(400, "至少上传 1 张商品图片");
        }
        if (images.size() > MAX_IMAGES) {
            throw new BusinessException(400, "商品图片不能超过 " + MAX_IMAGES + " 张");
        }

        List<String> normalized = new ArrayList<>(images.size());
        for (String image : images) {
            String value = trimToNull(image);
            if (value == null) {
                throw new BusinessException(400, "图片地址不能为空");
            }
            if (value.length() > 512) {
                throw new BusinessException(400, "图片地址不能超过 512 个字符");
            }
            if (!value.matches(IMAGE_URL_PATTERN)) {
                throw new BusinessException(400, "图片地址必须为 HTTP/HTTPS URL 或系统上传地址");
            }
            normalized.add(value);
        }
        return normalized;
    }

    private String serializeImages(List<String> images) {
        try {
            return objectMapper.writeValueAsString(normalizeImages(images));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize item images", exception);
        }
    }

    private List<String> deserializeImages(String imageUrls) {
        if (imageUrls == null || imageUrls.isBlank()) {
            return List.of();
        }
        try {
            JsonNode node = objectMapper.readTree(imageUrls);
            if (node.isArray()) {
                List<String> images = new ArrayList<>();
                node.forEach(element -> {
                    if (element.isTextual()) {
                        images.add(element.asText());
                    }
                });
                return images;
            }
            if (node.isTextual()) {
                return List.of(node.asText());
            }
            return List.of(imageUrls);
        } catch (JsonProcessingException exception) {
            return List.of(imageUrls);
        }
    }

    private Item getExistingItem(Long id) {
        Item item = itemMapper.selectById(id);
        if (item == null) {
            throw new BusinessException(404, "商品不存在");
        }
        return item;
    }

    private Item selectFresh(Long id, Item fallback) {
        Item item = itemMapper.selectById(id);
        return item == null ? fallback : item;
    }

    private void requireAuthenticated(User currentUser) {
        if (currentUser == null) {
            throw new UnauthorizedException("请先登录");
        }
    }

    private void requireVerified(User currentUser) {
        requireAuthenticated(currentUser);
        if (!AuthStatus.VERIFIED.equals(currentUser.getAuthStatus())) {
            throw new AuthForbiddenException("仅完成校园认证的用户可执行该操作");
        }
    }

    private void requireAdmin(User currentUser) {
        requireAuthenticated(currentUser);
        if (!UserRole.ADMIN.equals(currentUser.getRole())) {
            throw new AuthForbiddenException("仅管理员可执行该操作");
        }
    }

    private void requireOwner(Item item, User currentUser) {
        requireAuthenticated(currentUser);
        if (!Objects.equals(item.getSellerId(), currentUser.getId())) {
            throw new AuthForbiddenException("仅商品所有者可执行该操作");
        }
    }

    private boolean canManage(User currentUser, Item item) {
        if (currentUser == null) {
            return false;
        }
        return Objects.equals(item.getSellerId(), currentUser.getId())
                || UserRole.ADMIN.equals(currentUser.getRole());
    }

    private ItemStatus parseStatus(String status) {
        String normalized = trimToNull(status);
        if (normalized == null) {
            return null;
        }
        try {
            return ItemStatus.valueOf(normalized.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(400, "无效的商品状态");
        }
    }

    private String normalizeSort(String sort) {
        String normalized = trimToNull(sort);
        if (normalized == null) {
            return "LATEST";
        }
        String value = normalized.replace('-', '_').toLowerCase(Locale.ROOT);
        return switch (value) {
            case "latest", "default", "create_time_desc", "newest" -> "LATEST";
            case "price_asc", "priceasc" -> "PRICE_ASC";
            case "price_desc", "pricedesc", "price" -> "PRICE_DESC";
            case "popular", "hot", "view_count_desc" -> "POPULAR";
            default -> throw new BusinessException(400, "排序方式仅支持 latest、price_asc、price_desc、popular");
        };
    }

    private int normalizePage(Integer page) {
        if (page == null) {
            return 1;
        }
        if (page < 1) {
            throw new BusinessException(400, "页码必须大于 0");
        }
        return page;
    }

    private int normalizeSize(Integer size) {
        if (size == null) {
            return DEFAULT_PAGE_SIZE;
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException(400, "每页数量必须在 1 到 " + MAX_PAGE_SIZE + " 之间");
        }
        return size;
    }

    private String escapeLike(String keyword) {
        if (keyword == null) {
            return null;
        }
        return keyword
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private ItemDTO toDto(Item item) {
        ItemDTO dto = new ItemDTO();
        fillDto(dto, item);
        return dto;
    }

    private void fillDto(ItemDTO dto, Item item) {
        dto.setId(item.getId());
        dto.setSellerId(item.getSellerId());
        dto.setCategoryId(item.getCategoryId());
        dto.setCampusId(item.getCampusId());
        dto.setTitle(item.getTitle());
        dto.setDescription(item.getDescription());
        dto.setCondition(item.getItemCondition());
        dto.setPrice(item.getPrice());
        dto.setOriginalPrice(item.getOriginalPrice());
        dto.setImages(deserializeImages(item.getImageUrls()));
        dto.setDeliveryMethod(item.getDeliveryMethod());
        dto.setStatus(item.getStatus());
        dto.setAuditStatus(item.getAuditStatus());
        dto.setRejectReason(item.getRejectReason());
        dto.setReviewerId(item.getReviewerId());
        dto.setReviewedAt(item.getReviewedAt());
        dto.setViewCount(item.getViewCount());
        dto.setCreatedAt(item.getCreatedAt());
        dto.setUpdatedAt(item.getUpdatedAt());
    }

    private Item copyItem(Item source) {
        Item copy = new Item();
        copy.setId(source.getId());
        copy.setSellerId(source.getSellerId());
        copy.setCategoryId(source.getCategoryId());
        copy.setCampusId(source.getCampusId());
        copy.setTitle(source.getTitle());
        copy.setDescription(source.getDescription());
        copy.setItemCondition(source.getItemCondition());
        copy.setPrice(source.getPrice());
        copy.setOriginalPrice(source.getOriginalPrice());
        copy.setImageUrls(source.getImageUrls());
        copy.setDeliveryMethod(source.getDeliveryMethod());
        copy.setStatus(source.getStatus());
        copy.setAuditStatus(source.getAuditStatus());
        copy.setRejectReason(source.getRejectReason());
        copy.setReviewerId(source.getReviewerId());
        copy.setReviewedAt(source.getReviewedAt());
        copy.setViewCount(source.getViewCount());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    private void applyUpdate(Item target, Item update) {
        if (update.getCategoryId() != null) {
            target.setCategoryId(update.getCategoryId());
        }
        if (update.getCampusId() != null) {
            target.setCampusId(update.getCampusId());
        }
        if (update.getTitle() != null) {
            target.setTitle(update.getTitle());
        }
        if (update.getDescription() != null) {
            target.setDescription(update.getDescription());
        }
        if (update.getItemCondition() != null) {
            target.setItemCondition(update.getItemCondition());
        }
        if (update.getPrice() != null) {
            target.setPrice(update.getPrice());
        }
        if (update.getOriginalPrice() != null) {
            target.setOriginalPrice(update.getOriginalPrice());
        }
        if (update.getImageUrls() != null) {
            target.setImageUrls(update.getImageUrls());
        }
        if (update.getDeliveryMethod() != null) {
            target.setDeliveryMethod(update.getDeliveryMethod());
        }
    }
}
