package com.qingshi.item.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qingshi.auth.domain.AuthStatus;
import com.qingshi.auth.domain.UserRole;
import com.qingshi.auth.exception.AuthForbiddenException;
import com.qingshi.auth.service.InputSafetyService;
import com.qingshi.common.BusinessException;
import com.qingshi.common.PageResult;
import com.qingshi.item.config.ItemAuditProperties;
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
import com.qingshi.user.entity.User;
import com.qingshi.user.mapper.UserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ItemServiceTest {

    private ItemMapper itemMapper;
    private CategoryMapper categoryMapper;
    private CampusMapper campusMapper;
    private UserMapper userMapper;
    private SearchHistoryService searchHistoryService;
    private ItemAuditProperties auditProperties;
    private ItemService itemService;

    @BeforeEach
    void setUp() {
        itemMapper = mock(ItemMapper.class);
        categoryMapper = mock(CategoryMapper.class);
        campusMapper = mock(CampusMapper.class);
        userMapper = mock(UserMapper.class);
        searchHistoryService = mock(SearchHistoryService.class);
        auditProperties = new ItemAuditProperties();

        ItemContentSafetyService contentSafetyService = new ItemContentSafetyService(
                new InputSafetyService(),
                auditProperties
        );
        ItemAuditPolicy auditPolicy = new ItemAuditPolicy(auditProperties);
        itemService = new ItemService(
                itemMapper,
                categoryMapper,
                campusMapper,
                userMapper,
                new ObjectMapper(),
                contentSafetyService,
                auditPolicy,
                searchHistoryService
        );
    }

    @Test
    void createRejectsUnverifiedUser() {
        User user = user(1L, 10L, UserRole.USER, AuthStatus.UNVERIFIED);

        assertThatThrownBy(() -> itemService.create(user, createRequest()))
                .isInstanceOf(AuthForbiddenException.class);

        verify(itemMapper, never()).insert(any(Item.class));
    }

    @Test
    void createStoresPendingItemAndJsonArrayImages() {
        User user = user(1L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        CreateItemRequest request = createRequest();
        request.setImages(List.of("https://img.example.com/a.jpg", "/uploads/items/b.png"));
        prepareCreateReferences();
        doAnswer(invocation -> {
            Item item = invocation.getArgument(0);
            item.setId(100L);
            return 1;
        }).when(itemMapper).insert(any(Item.class));

        ItemDTO result = itemService.create(user, request);

        ArgumentCaptor<Item> captor = ArgumentCaptor.forClass(Item.class);
        verify(itemMapper).insert(captor.capture());
        Item inserted = captor.getValue();
        assertThat(inserted.getSellerId()).isEqualTo(1L);
        assertThat(inserted.getStatus()).isEqualTo(ItemStatus.PENDING);
        assertThat(inserted.getAuditStatus()).isEqualTo("PENDING");
        assertThat(inserted.getImageUrls())
                .isEqualTo("[\"https://img.example.com/a.jpg\",\"/uploads/items/b.png\"]");

        assertThat(result.getId()).isEqualTo(100L);
        assertThat(result.getStatus()).isEqualTo(ItemStatus.PENDING);
        assertThat(result.getCondition()).isEqualTo("九成新");
        assertThat(result.getImages()).containsExactly(
                "https://img.example.com/a.jpg",
                "/uploads/items/b.png"
        );
    }

    @Test
    void createAutoApprovesWhenAuditRuleAllowsIt() {
        auditProperties.setAutoApproveEnabled(true);
        auditProperties.setAutoApproveMaxPrice(new BigDecimal("50.00"));
        User user = user(1L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        prepareCreateReferences();
        doAnswer(invocation -> {
            Item item = invocation.getArgument(0);
            item.setId(101L);
            return 1;
        }).when(itemMapper).insert(any(Item.class));

        ItemDTO result = itemService.create(user, createRequest());

        assertThat(result.getStatus()).isEqualTo(ItemStatus.ON_SALE);
        assertThat(result.getAuditStatus()).isEqualTo("APPROVED");
        assertThat(result.getReviewedAt()).isNotNull();
    }

    @Test
    void createRejectsSensitiveContentAndMissingImages() {
        User user = user(1L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        prepareCreateReferences();

        CreateItemRequest sensitive = createRequest();
        sensitive.setTitle("代考服务");
        assertThatThrownBy(() -> itemService.create(user, sensitive))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("敏感内容");

        CreateItemRequest noImage = createRequest();
        noImage.setImages(List.of());
        assertThatThrownBy(() -> itemService.create(user, noImage))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("至少上传 1 张");
    }

    @Test
    void updateRejectsNonOwner() {
        User owner = user(1L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        User other = user(2L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        when(itemMapper.selectById(100L)).thenReturn(item(100L, owner.getId(), ItemStatus.PENDING));
        UpdateItemRequest request = new UpdateItemRequest();
        request.setTitle("新标题");

        assertThatThrownBy(() -> itemService.update(other, 100L, request))
                .isInstanceOf(AuthForbiddenException.class);

        verify(itemMapper, never()).updateById(any(Item.class));
    }

    @Test
    void updateRejectsUnverifiedOwner() {
        User owner = user(1L, 10L, UserRole.USER, AuthStatus.UNVERIFIED);
        UpdateItemRequest request = new UpdateItemRequest();
        request.setTitle("新标题");

        assertThatThrownBy(() -> itemService.update(owner, 100L, request))
                .isInstanceOf(AuthForbiddenException.class);

        verify(itemMapper, never()).selectById(100L);
    }

    @Test
    void updateRejectedItemResubmitsAndClearsRejectReason() {
        User owner = user(1L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        Item rejected = item(100L, owner.getId(), ItemStatus.REJECTED);
        rejected.setAuditStatus("REJECTED");
        rejected.setRejectReason("图片不清晰");
        Item updated = item(100L, owner.getId(), ItemStatus.PENDING);
        updated.setTitle("修改后的标题");
        updated.setAuditStatus("PENDING");
        when(itemMapper.selectById(100L)).thenReturn(rejected, updated);

        UpdateItemRequest request = new UpdateItemRequest();
        request.setTitle("修改后的标题");
        ItemDTO result = itemService.update(owner, 100L, request);

        verify(itemMapper).updateAuditState(
                eq(100L),
                eq(ItemStatus.PENDING),
                eq("PENDING"),
                isNull(),
                isNull(),
                isNull()
        );
        assertThat(result.getStatus()).isEqualTo(ItemStatus.PENDING);
        assertThat(result.getRejectReason()).isNull();
    }

    @Test
    void offShelfAndOnShelfEnforceAuditTransition() {
        User owner = user(1L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        Item onSale = item(100L, owner.getId(), ItemStatus.ON_SALE);
        Item offShelf = item(100L, owner.getId(), ItemStatus.OFF_SHELF);
        when(itemMapper.selectById(100L)).thenReturn(onSale, offShelf);

        assertThat(itemService.offShelf(owner, 100L).getStatus()).isEqualTo(ItemStatus.OFF_SHELF);

        Item pending = item(100L, owner.getId(), ItemStatus.PENDING);
        when(itemMapper.selectById(100L)).thenReturn(offShelf, pending);
        ItemDTO onResult = itemService.onShelf(owner, 100L);
        verify(itemMapper).updateAuditState(
                eq(100L),
                eq(ItemStatus.PENDING),
                eq("PENDING"),
                isNull(),
                isNull(),
                isNull()
        );
        assertThat(onResult.getStatus()).isEqualTo(ItemStatus.PENDING);
    }

    @Test
    void adminCanApproveAndRejectPendingItems() {
        User admin = user(9L, 10L, UserRole.ADMIN, AuthStatus.VERIFIED);
        Item pending = item(100L, 2L, ItemStatus.PENDING);
        Item approved = item(100L, 2L, ItemStatus.ON_SALE);
        approved.setAuditStatus("APPROVED");
        when(itemMapper.selectById(100L)).thenReturn(pending, approved);

        ItemDTO approveResult = itemService.approve(admin, 100L);
        verify(itemMapper).updateAuditState(
                eq(100L),
                eq(ItemStatus.ON_SALE),
                eq("APPROVED"),
                isNull(),
                eq(9L),
                any(LocalDateTime.class)
        );
        assertThat(approveResult.getStatus()).isEqualTo(ItemStatus.ON_SALE);

        Item rejected = item(100L, 2L, ItemStatus.REJECTED);
        rejected.setAuditStatus("REJECTED");
        rejected.setRejectReason("描述与图片不符");
        when(itemMapper.selectById(100L)).thenReturn(pending, rejected);
        ItemRejectRequest rejectRequest = new ItemRejectRequest();
        rejectRequest.setReason("描述与图片不符");
        ItemDTO rejectResult = itemService.reject(admin, 100L, rejectRequest);
        assertThat(rejectResult.getStatus()).isEqualTo(ItemStatus.REJECTED);
        assertThat(rejectResult.getRejectReason()).isEqualTo("描述与图片不符");
    }

    @Test
    void resubmitOnlyAllowsRejectedItem() {
        User owner = user(1L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        Item rejected = item(100L, owner.getId(), ItemStatus.REJECTED);
        Item pending = item(100L, owner.getId(), ItemStatus.PENDING);
        when(itemMapper.selectById(100L)).thenReturn(rejected, pending);

        ItemDTO result = itemService.resubmit(owner, 100L);

        assertThat(result.getStatus()).isEqualTo(ItemStatus.PENDING);
        verify(itemMapper).updateAuditState(
                eq(100L),
                eq(ItemStatus.PENDING),
                eq("PENDING"),
                isNull(),
                isNull(),
                isNull()
        );
    }

    @Test
    void searchUsesAllFiltersPopularSortAndRecordsHistory() {
        User user = user(1L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        Item found = item(100L, 2L, ItemStatus.ON_SALE);
        when(itemMapper.searchOnSale(
                ArgumentMatchers.<Page<Item>>any(),
                eq("book!%"),
                eq(2L),
                eq(3L),
                eq(new BigDecimal("10.00")),
                eq(new BigDecimal("50.00")),
                eq("九成新"),
                eq("CAMPUS_MEET"),
                eq(10L),
                eq("POPULAR")
        )).thenAnswer(invocation -> {
            Page<Item> page = invocation.getArgument(0);
            page.setTotal(1);
            page.setRecords(List.of(found));
            return page;
        });

        ItemSearchRequest request = new ItemSearchRequest();
        request.setKeyword(" book% ");
        request.setCategoryId(2L);
        request.setCampusId(3L);
        request.setMinPrice(new BigDecimal("10.00"));
        request.setMaxPrice(new BigDecimal("50.00"));
        request.setCondition("九成新");
        request.setDeliveryMethod("campus_meet");
        request.setSort("popular");

        PageResult<ItemDTO> result = itemService.search(user, request);

        assertThat(result.getTotal()).isEqualTo(1);
        assertThat(result.getRecords()).extracting(ItemDTO::getId).containsExactly(100L);
        verify(searchHistoryService).record(user, "book%");
    }

    @Test
    void searchRejectsInvalidPriceRange() {
        ItemSearchRequest request = new ItemSearchRequest();
        request.setMinPrice(new BigDecimal("20.00"));
        request.setMaxPrice(new BigDecimal("10.00"));

        assertThatThrownBy(() -> itemService.search(null, request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("最低价格");
    }

    @Test
    void detailIncrementsViewAndReturnsSellerRelatedItemsAndRiskWarning() {
        User seller = user(2L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        seller.setNickname("卖家昵称");
        seller.setCreditScore(96);
        Item item = item(100L, 2L, ItemStatus.ON_SALE);
        item.setViewCount(3);
        when(itemMapper.selectById(100L)).thenReturn(item);
        when(userMapper.selectById(2L)).thenReturn(seller);
        when(itemMapper.selectRelated(100L, 2L, 10L, 4))
                .thenReturn(List.of(item(101L, 3L, ItemStatus.ON_SALE)));

        ItemDetailDTO result = itemService.getDetail(
                user(1L, 10L, UserRole.USER, AuthStatus.VERIFIED),
                100L
        );

        assertThat(result.getViewCount()).isEqualTo(4);
        assertThat(result.getSellerNickname()).isEqualTo("卖家昵称");
        assertThat(result.getSellerAuthStatus()).isEqualTo(AuthStatus.VERIFIED);
        assertThat(result.getSellerCertified()).isTrue();
        assertThat(result.getSellerCreditScore()).isEqualTo(96);
        assertThat(result.getRelatedItems()).extracting(ItemDTO::getId).containsExactly(101L);
        assertThat(result.getRiskWarning()).contains("当面验货");
        verify(itemMapper).incrementViewCount(100L);
    }

    @Test
    void detailHidesNonOnSaleItemFromOtherUsers() {
        User other = user(3L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        when(itemMapper.selectById(100L)).thenReturn(item(100L, 2L, ItemStatus.PENDING));

        assertThatThrownBy(() -> itemService.getDetail(other, 100L))
                .isInstanceOf(AuthForbiddenException.class);
    }

    @Test
    void detailAllowsOwnerAndAdminToViewNonOnSaleItem() {
        User owner = user(2L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        User admin = user(1L, 10L, UserRole.ADMIN, AuthStatus.VERIFIED);
        when(itemMapper.selectById(100L)).thenReturn(item(100L, 2L, ItemStatus.PENDING));
        when(userMapper.selectById(2L)).thenReturn(owner);

        assertThat(itemService.getDetail(owner, 100L).getId()).isEqualTo(100L);
        assertThat(itemService.getDetail(admin, 100L).getId()).isEqualTo(100L);
    }

    @Test
    void listMyItemsFiltersByStatusAndPaginates() {
        User user = user(1L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        Item sale = item(100L, 1L, ItemStatus.ON_SALE);
        when(itemMapper.selectPage(
                ArgumentMatchers.<Page<Item>>any(),
                ArgumentMatchers.<Wrapper<Item>>any()
        )).thenAnswer(invocation -> {
            Page<Item> page = invocation.getArgument(0);
            page.setRecords(List.of(sale));
            page.setTotal(1);
            return page;
        });

        PageResult<ItemDTO> result = itemService.listMyItems(user, "on_sale", 1, 10);

        assertThat(result.getTotal()).isEqualTo(1);
        assertThat(result.getRecords()).extracting(ItemDTO::getStatus).containsExactly(ItemStatus.ON_SALE);
    }

    private void prepareCreateReferences() {
        when(categoryMapper.selectById(2L)).thenReturn(enabledCategory(2L));
        when(campusMapper.selectById(10L)).thenReturn(enabledCampus(10L));
    }

    private CreateItemRequest createRequest() {
        CreateItemRequest request = new CreateItemRequest();
        request.setTitle("计算机教材");
        request.setDescription("九成新，无笔记");
        request.setPrice(new BigDecimal("35.00"));
        request.setOriginalPrice(new BigDecimal("89.00"));
        request.setCondition("九成新");
        request.setCategoryId(2L);
        request.setCampusId(10L);
        request.setDeliveryMethod("CAMPUS_MEET");
        request.setImages(List.of("https://img.example.com/a.jpg"));
        return request;
    }

    private User user(Long id, Long campusId, String role, String authStatus) {
        User user = new User();
        user.setId(id);
        user.setCampusId(campusId);
        user.setRole(role);
        user.setAuthStatus(authStatus);
        user.setStatus("ACTIVE");
        user.setNickname("用户" + id);
        user.setCreditScore(100);
        return user;
    }

    private Category enabledCategory(Long id) {
        Category category = new Category();
        category.setId(id);
        category.setStatus("ENABLED");
        return category;
    }

    private Campus enabledCampus(Long id) {
        Campus campus = new Campus();
        campus.setId(id);
        campus.setStatus("ENABLED");
        return campus;
    }

    private Item item(Long id, Long sellerId, ItemStatus status) {
        Item item = new Item();
        item.setId(id);
        item.setSellerId(sellerId);
        item.setCategoryId(2L);
        item.setCampusId(10L);
        item.setTitle("计算机教材");
        item.setDescription("九成新，无笔记");
        item.setItemCondition("九成新");
        item.setPrice(new BigDecimal("35.00"));
        item.setOriginalPrice(new BigDecimal("89.00"));
        item.setImageUrls("[\"https://img.example.com/a.jpg\"]");
        item.setDeliveryMethod("CAMPUS_MEET");
        item.setStatus(status);
        item.setAuditStatus(status == ItemStatus.ON_SALE ? "APPROVED" : "PENDING");
        item.setViewCount(0);
        item.setCreatedAt(LocalDateTime.of(2026, 12, 14, 12, 0));
        item.setUpdatedAt(LocalDateTime.of(2026, 12, 14, 12, 0));
        return item;
    }
}
