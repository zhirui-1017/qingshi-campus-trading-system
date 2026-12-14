package com.qingshi.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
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
import com.qingshi.item.entity.Item;
import com.qingshi.item.entity.ItemStatus;
import com.qingshi.item.mapper.ItemMapper;
import com.qingshi.order.config.OrderProperties;
import com.qingshi.order.domain.OrderDeliveryMethod;
import com.qingshi.order.domain.OrderStatus;
import com.qingshi.order.dto.AfterSaleRequest;
import com.qingshi.order.dto.CancelOrderRequest;
import com.qingshi.order.dto.CreateOrderRequest;
import com.qingshi.order.dto.DeliverOrderRequest;
import com.qingshi.order.dto.OrderItemDTO;
import com.qingshi.order.dto.OrderTimelineDTO;
import com.qingshi.order.dto.RejectOrderRequest;
import com.qingshi.order.dto.TradeOrderDTO;
import com.qingshi.order.dto.TradeOrderDetailDTO;
import com.qingshi.order.entity.TradeOrder;
import com.qingshi.order.entity.TradeOrderTrace;
import com.qingshi.order.event.OrderCompletedEvent;
import com.qingshi.order.mapper.TradeOrderMapper;
import com.qingshi.order.mapper.TradeOrderTraceMapper;
import com.qingshi.user.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class TradeOrderService {

    private static final String ORDER_LOCK_PREFIX = "order:lock:";
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_PAGE_SIZE = 100;
    private static final String ROLE_BUYER = "BUYER";
    private static final String ROLE_SELLER = "SELLER";
    private static final String ROLE_SYSTEM = "SYSTEM";
    private static final String DEFAULT_REJECT_REASON = "卖家拒绝订单";
    private static final DateTimeFormatter ORDER_NO_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");
    private static final DateTimeFormatter SPACE_DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DefaultRedisScript<Long> RELEASE_LOCK_SCRIPT = new DefaultRedisScript<>(
            """
                    if redis.call('get', KEYS[1]) == ARGV[1] then
                        return redis.call('del', KEYS[1])
                    end
                    return 0
                    """,
            Long.class
    );

    private final TradeOrderMapper tradeOrderMapper;
    private final TradeOrderTraceMapper traceMapper;
    private final ItemMapper itemMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final OrderStateMachine orderStateMachine;
    private final ObjectMapper objectMapper;
    private final OrderProperties orderProperties;
    private final ApplicationEventPublisher applicationEventPublisher;

    /**
     * 下单时立即占用商品：商品 ON_SALE -> RESERVED，订单进入 PENDING_SELLER。
     * 即使 Redis 锁在 5 分钟后过期，RESERVED 状态仍可阻止重复下单。
     */
    @Transactional
    public TradeOrderDTO create(User currentUser, CreateOrderRequest request) {
        requireVerifiedBuyer(currentUser);
        if (request == null || request.getItemId() == null) {
            throw new BusinessException(400, "商品 ID 不能为空");
        }

        Long itemId = request.getItemId();
        String lockKey = lockKey(itemId);
        String lockToken = UUID.randomUUID().toString();
        acquireOrderLock(lockKey, lockToken);

        try {
            Item item = getExistingItem(itemId);
            if (Objects.equals(item.getSellerId(), currentUser.getId())) {
                throw new BusinessException(400, "不能购买自己发布的商品");
            }
            if (!ItemStatus.ON_SALE.equals(item.getStatus())) {
                throw new BusinessException(409, "商品当前不可购买");
            }

            Long activeOrderCount = tradeOrderMapper.selectCount(activeOrderQuery(itemId));
            if (activeOrderCount != null && activeOrderCount > 0) {
                throw new BusinessException(409, "该商品已有进行中的订单");
            }

            String deliveryMethod = OrderDeliveryMethod.normalize(request.getDeliveryMethod());
            String remark = normalizeOptionalText(request.getRemark(), "备注", 512);

            int updated = itemMapper.update(null, new LambdaUpdateWrapper<Item>()
                    .eq(Item::getId, itemId)
                    .eq(Item::getStatus, ItemStatus.ON_SALE)
                    .set(Item::getStatus, ItemStatus.RESERVED));
            if (updated != 1) {
                throw new BusinessException(409, "商品当前不可购买");
            }

            LocalDateTime now = LocalDateTime.now();
            TradeOrder order = new TradeOrder();
            order.setOrderNo(generateOrderNo(now));
            order.setItemId(itemId);
            order.setBuyerId(currentUser.getId());
            order.setSellerId(item.getSellerId());
            order.setCampusId(item.getCampusId() == null
                    ? currentUser.getCampusId()
                    : item.getCampusId());
            order.setAmount(item.getPrice());
            order.setDeliveryMethod(deliveryMethod);
            order.setDeliveryInfo(null);
            order.setBuyerDeliveryInfo(null);
            order.setBuyerDeliveryTime(null);
            order.setStatus(OrderStatus.PENDING_SELLER.name());
            order.setCancelReason(null);
            order.setRemark(remark);
            order.setCreateTime(now);
            order.setConfirmTime(null);
            order.setDeliverTime(null);
            order.setCompleteTime(null);
            tradeOrderMapper.insert(order);
            recordTrace(
                    order,
                    currentUser.getId(),
                    ROLE_BUYER,
                    "CREATE",
                    null,
                    OrderStatus.PENDING_SELLER.name(),
                    "买方创建订单，等待卖家确认",
                    now
            );
            return toDto(order);
        } catch (DuplicateKeyException exception) {
            releaseOwnedLockQuietly(lockKey, lockToken);
            throw new BusinessException(409, "该商品已有进行中的订单");
        } catch (RuntimeException exception) {
            releaseOwnedLockQuietly(lockKey, lockToken);
            throw exception;
        }
    }

    @Transactional
    public TradeOrderDTO confirm(User currentUser, Long orderId) {
        requireAuthenticated(currentUser);
        TradeOrder order = getOrderForUpdate(orderId);
        requireSeller(order, currentUser);
        String fromStatus = order.getStatus();
        orderStateMachine.transition(order, OrderStatus.TO_DELIVER);
        ensureItemReserved(order.getItemId());

        LocalDateTime now = LocalDateTime.now();
        order.setConfirmTime(now);
        tradeOrderMapper.updateById(order);
        recordTrace(
                order,
                currentUser.getId(),
                ROLE_SELLER,
                "SELLER_CONFIRM",
                fromStatus,
                OrderStatus.TO_DELIVER.name(),
                "卖家确认订单，等待交付",
                now
        );
        return toDto(order);
    }

    @Transactional
    public TradeOrderDTO reject(User currentUser, Long orderId, RejectOrderRequest request) {
        requireAuthenticated(currentUser);
        TradeOrder order = getOrderForUpdate(orderId);
        requireSeller(order, currentUser);
        String fromStatus = order.getStatus();
        orderStateMachine.transition(order, OrderStatus.CANCELLED);

        String reason = normalizeOptionalText(
                request == null ? null : request.getReason(),
                "拒绝原因",
                512
        );
        LocalDateTime now = LocalDateTime.now();
        String finalReason = reason == null ? DEFAULT_REJECT_REASON : reason;
        order.setCancelReason(finalReason);
        tradeOrderMapper.updateById(order);
        restoreItemOnSale(order.getItemId());
        recordTrace(
                order,
                currentUser.getId(),
                ROLE_SELLER,
                "SELLER_REJECT",
                fromStatus,
                OrderStatus.CANCELLED.name(),
                "卖家拒绝订单：" + finalReason,
                now
        );
        releaseLockAfterCommit(order.getItemId());
        return toDto(order);
    }

    @Transactional
    public TradeOrderDTO deliver(User currentUser, Long orderId, DeliverOrderRequest request) {
        requireAuthenticated(currentUser);
        if (request == null) {
            throw new BusinessException(400, "交付信息不能为空");
        }
        String deliveryInfo = normalizeRequiredText(request.getDeliveryInfo(), "交付信息", 512);

        TradeOrder order = getOrderForUpdate(orderId);
        requireSeller(order, currentUser);
        String fromStatus = order.getStatus();
        orderStateMachine.transition(order, OrderStatus.DELIVERING);

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime deliverTime = normalizeDeliveryTime(request.getDeliveryTime(), now);
        order.setDeliveryInfo(deliveryInfo);
        order.setDeliverTime(deliverTime);
        tradeOrderMapper.updateById(order);
        recordTrace(
                order,
                currentUser.getId(),
                ROLE_SELLER,
                "SELLER_DELIVER",
                fromStatus,
                OrderStatus.DELIVERING.name(),
                "卖家登记交付信息：" + deliveryInfo,
                now
        );
        return toDto(order);
    }

    @Transactional
    public TradeOrderDTO recordBuyerDelivery(
            User currentUser,
            Long orderId,
            DeliverOrderRequest request) {
        requireAuthenticated(currentUser);
        if (request == null) {
            throw new BusinessException(400, "交付信息不能为空");
        }
        String deliveryInfo = normalizeRequiredText(request.getDeliveryInfo(), "交付信息", 512);

        TradeOrder order = getOrderForUpdate(orderId);
        requireBuyer(order, currentUser);
        orderStateMachine.requireStatus(
                order,
                Set.of(OrderStatus.TO_DELIVER, OrderStatus.DELIVERING),
                "订单当前状态不允许买方登记交付信息"
        );

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime deliveryTime = normalizeDeliveryTime(request.getDeliveryTime(), now);
        order.setBuyerDeliveryInfo(deliveryInfo);
        order.setBuyerDeliveryTime(deliveryTime);
        tradeOrderMapper.updateById(order);
        recordTrace(
                order,
                currentUser.getId(),
                ROLE_BUYER,
                "BUYER_DELIVERY_RECORD",
                order.getStatus(),
                order.getStatus(),
                "买方登记交付信息：" + deliveryInfo,
                now
        );
        return toDto(order);
    }

    @Transactional
    public TradeOrderDTO confirmReceipt(User currentUser, Long orderId) {
        requireAuthenticated(currentUser);
        TradeOrder order = getOrderForUpdate(orderId);
        requireBuyer(order, currentUser);
        completeOrder(
                order,
                currentUser.getId(),
                ROLE_BUYER,
                "BUYER_CONFIRM_RECEIPT",
                "买方确认收货，交易完成",
                false
        );
        return toDto(order);
    }

    @Transactional
    public TradeOrderDTO cancel(User currentUser, Long orderId, CancelOrderRequest request) {
        requireAuthenticated(currentUser);
        if (request == null) {
            throw new BusinessException(400, "取消原因不能为空");
        }
        String reason = normalizeRequiredText(request.getReason(), "取消原因", 512);

        TradeOrder order = getOrderForUpdate(orderId);
        requireParticipant(order, currentUser);
        if (order.getDeliverTime() != null) {
            throw new BusinessException(409, "订单已登记交付，不能直接取消");
        }

        String fromStatus = order.getStatus();
        orderStateMachine.transition(order, OrderStatus.CANCELLED);
        LocalDateTime now = LocalDateTime.now();
        order.setCancelReason(reason);
        tradeOrderMapper.updateById(order);
        restoreItemOnSale(order.getItemId());
        recordTrace(
                order,
                currentUser.getId(),
                participantRole(order, currentUser),
                "CANCEL",
                fromStatus,
                OrderStatus.CANCELLED.name(),
                "订单取消：" + reason,
                now
        );
        releaseLockAfterCommit(order.getItemId());
        return toDto(order);
    }

    @Transactional
    public TradeOrderDTO afterSale(User currentUser, Long orderId, AfterSaleRequest request) {
        requireAuthenticated(currentUser);
        if (request == null) {
            throw new BusinessException(400, "售后原因不能为空");
        }
        String reason = normalizeRequiredText(request.getReason(), "售后原因", 512);

        TradeOrder order = getOrderForUpdate(orderId);
        requireParticipant(order, currentUser);
        String fromStatus = order.getStatus();
        orderStateMachine.transition(order, OrderStatus.AFTER_SALE);
        LocalDateTime now = LocalDateTime.now();
        order.setCancelReason(reason);
        tradeOrderMapper.updateById(order);
        recordTrace(
                order,
                currentUser.getId(),
                participantRole(order, currentUser),
                "AFTER_SALE",
                fromStatus,
                OrderStatus.AFTER_SALE.name(),
                "发起售后或纠纷：" + reason,
                now
        );
        return toDto(order);
    }

    public PageResult<TradeOrderDTO> listMyOrders(
            User currentUser,
            String role,
            String status,
            Long campusId,
            String startTime,
            String endTime,
            Integer page,
            Integer size) {
        requireAuthenticated(currentUser);
        String normalizedRole = normalizeListRole(role);
        OrderStatus statusFilter = parseOptionalStatus(status);
        LocalDateTime start = parseOptionalDateTime(startTime, "startTime");
        LocalDateTime end = parseOptionalDateTime(endTime, "endTime");
        if (start != null && end != null && start.isAfter(end)) {
            throw new BusinessException(400, "startTime 不能晚于 endTime");
        }
        int pageNumber = normalizePage(page);
        int pageSize = normalizeSize(size);

        LambdaQueryWrapper<TradeOrder> query = new LambdaQueryWrapper<>();
        if ("buyer".equals(normalizedRole)) {
            query.eq(TradeOrder::getBuyerId, currentUser.getId());
        } else {
            query.eq(TradeOrder::getSellerId, currentUser.getId());
        }
        if (statusFilter != null) {
            query.eq(TradeOrder::getStatus, statusFilter.name());
        }
        Long effectiveCampusId = resolveCampusFilter(currentUser, campusId);
        if (effectiveCampusId != null) {
            query.eq(TradeOrder::getCampusId, effectiveCampusId);
        }
        if (start != null) {
            query.ge(TradeOrder::getCreateTime, start);
        }
        if (end != null) {
            query.le(TradeOrder::getCreateTime, end);
        }
        query.orderByDesc(TradeOrder::getCreateTime).orderByDesc(TradeOrder::getId);

        Page<TradeOrder> pageRequest = new Page<>(pageNumber, pageSize);
        Page<TradeOrder> pageResult = tradeOrderMapper.selectPage(pageRequest, query);
        if (pageResult == null) {
            return PageResult.of(List.of(), 0, pageNumber, pageSize);
        }
        List<TradeOrder> records = pageResult.getRecords() == null
                ? List.of()
                : pageResult.getRecords();
        return PageResult.of(
                records.stream().map(this::toDto).toList(),
                pageResult.getTotal(),
                pageResult.getCurrent() > 0 ? pageResult.getCurrent() : pageNumber,
                pageResult.getSize() > 0 ? pageResult.getSize() : pageSize
        );
    }

    public TradeOrderDetailDTO getDetail(User currentUser, Long orderId) {
        requireAuthenticated(currentUser);
        TradeOrder order = getOrder(orderId);
        if (!isParticipant(order, currentUser) && !UserRole.ADMIN.equals(currentUser.getRole())) {
            throw new AuthForbiddenException("仅订单买卖双方或管理员可查看订单");
        }

        TradeOrderDetailDTO detail = new TradeOrderDetailDTO();
        fillDto(order, detail);
        detail.setItem(toOrderItemDto(itemMapper.selectById(order.getItemId())));
        detail.setTimeline(loadTimeline(order));
        return detail;
    }

    @Transactional
    public int cancelExpiredOrders() {
        int timeoutHours = Math.max(1, orderProperties.getConfirmTimeoutHours());
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime cutoff = now.minusHours(timeoutHours);
        List<TradeOrder> candidates = tradeOrderMapper.selectList(new LambdaQueryWrapper<TradeOrder>()
                .eq(TradeOrder::getStatus, OrderStatus.PENDING_SELLER.name())
                .lt(TradeOrder::getCreateTime, cutoff)
                .orderByAsc(TradeOrder::getCreateTime)
                .orderByAsc(TradeOrder::getId)
                .last("LIMIT " + scanBatchSize()));
        if (candidates == null || candidates.isEmpty()) {
            return 0;
        }

        int cancelled = 0;
        for (TradeOrder candidate : candidates) {
            TradeOrder order = tradeOrderMapper.selectByIdForUpdate(candidate.getId());
            if (order == null
                    || !OrderStatus.PENDING_SELLER.name().equals(order.getStatus())
                    || order.getCreateTime() == null
                    || !order.getCreateTime().isBefore(cutoff)) {
                continue;
            }

            String fromStatus = order.getStatus();
            String reason = "卖家超过 " + timeoutHours + " 小时未确认，系统自动取消";
            orderStateMachine.transition(order, OrderStatus.CANCELLED);
            order.setCancelReason(reason);
            tradeOrderMapper.updateById(order);
            restoreItemOnSale(order.getItemId());
            recordTrace(
                    order,
                    null,
                    ROLE_SYSTEM,
                    "TIMEOUT_CANCEL",
                    fromStatus,
                    OrderStatus.CANCELLED.name(),
                    reason,
                    now
            );
            releaseLockAfterCommit(order.getItemId());
            cancelled++;
        }
        return cancelled;
    }

    @Transactional
    public int autoConfirmReceiptOrders() {
        int autoConfirmDays = Math.max(0, orderProperties.getAutoConfirmReceiptDays());
        if (autoConfirmDays == 0) {
            return 0;
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime cutoff = now.minusDays(autoConfirmDays);
        List<TradeOrder> candidates = tradeOrderMapper.selectList(new LambdaQueryWrapper<TradeOrder>()
                .eq(TradeOrder::getStatus, OrderStatus.DELIVERING.name())
                .lt(TradeOrder::getDeliverTime, cutoff)
                .orderByAsc(TradeOrder::getDeliverTime)
                .orderByAsc(TradeOrder::getId)
                .last("LIMIT " + scanBatchSize()));
        if (candidates == null || candidates.isEmpty()) {
            return 0;
        }

        int completed = 0;
        for (TradeOrder candidate : candidates) {
            TradeOrder order = tradeOrderMapper.selectByIdForUpdate(candidate.getId());
            if (order == null
                    || !OrderStatus.DELIVERING.name().equals(order.getStatus())
                    || order.getDeliverTime() == null
                    || !order.getDeliverTime().isBefore(cutoff)) {
                continue;
            }

            completeOrder(
                    order,
                    null,
                    ROLE_SYSTEM,
                    "AUTO_CONFIRM_RECEIPT",
                    "交付超过 " + autoConfirmDays + " 天买方未确认，系统自动确认收货",
                    true
            );
            completed++;
        }
        return completed;
    }

    private void completeOrder(
            TradeOrder order,
            Long operatorId,
            String operatorRole,
            String action,
            String description,
            boolean autoConfirmed) {
        String fromStatus = order.getStatus();
        orderStateMachine.transition(order, OrderStatus.COMPLETED);
        markItemSold(order.getItemId());

        LocalDateTime now = LocalDateTime.now();
        order.setCompleteTime(now);
        tradeOrderMapper.updateById(order);
        recordTrace(
                order,
                operatorId,
                operatorRole,
                action,
                fromStatus,
                OrderStatus.COMPLETED.name(),
                description,
                now
        );
        publishCompletedEventAfterCommit(new OrderCompletedEvent(
                order.getId(),
                order.getBuyerId(),
                order.getSellerId(),
                autoConfirmed,
                now
        ));
    }

    private void recordTrace(
            TradeOrder order,
            Long operatorId,
            String operatorRole,
            String action,
            String fromStatus,
            String toStatus,
            String description,
            LocalDateTime createTime) {
        TradeOrderTrace trace = new TradeOrderTrace();
        trace.setOrderId(order.getId());
        trace.setOperatorId(operatorId);
        trace.setOperatorRole(operatorRole);
        trace.setAction(action);
        trace.setFromStatus(fromStatus);
        trace.setToStatus(toStatus);
        trace.setDescription(description);
        trace.setCreateTime(createTime);
        traceMapper.insert(trace);
    }

    private void publishCompletedEventAfterCommit(OrderCompletedEvent event) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    applicationEventPublisher.publishEvent(event);
                }
            });
        } else {
            applicationEventPublisher.publishEvent(event);
        }
    }

    private LambdaQueryWrapper<TradeOrder> activeOrderQuery(Long itemId) {
        List<String> activeStatuses = Arrays.stream(OrderStatus.values())
                .filter(OrderStatus::isActive)
                .map(Enum::name)
                .toList();
        return new LambdaQueryWrapper<TradeOrder>()
                .eq(TradeOrder::getItemId, itemId)
                .in(TradeOrder::getStatus, activeStatuses);
    }

    private void acquireOrderLock(String key, String token) {
        try {
            Duration ttl = Duration.ofMinutes(Math.max(1, orderProperties.getLockTtlMinutes()));
            Boolean acquired = stringRedisTemplate.opsForValue().setIfAbsent(key, token, ttl);
            if (!Boolean.TRUE.equals(acquired)) {
                throw new BusinessException(409, "商品正在交易中");
            }
        } catch (DataAccessException exception) {
            log.error("Failed to acquire order lock {}", key, exception);
            throw new BusinessException(503, "订单服务暂不可用，请稍后重试");
        }
    }

    private void releaseOwnedLockQuietly(String key, String token) {
        try {
            stringRedisTemplate.execute(RELEASE_LOCK_SCRIPT, List.of(key), token);
        } catch (DataAccessException exception) {
            log.warn("Failed to release owned order lock {}", key, exception);
        }
    }

    private void releaseLockAfterCommit(Long itemId) {
        String key = lockKey(itemId);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    deleteLockQuietly(key);
                }
            });
        } else {
            deleteLockQuietly(key);
        }
    }

    private void deleteLockQuietly(String key) {
        try {
            stringRedisTemplate.delete(key);
        } catch (DataAccessException exception) {
            log.warn("Failed to delete order lock {}", key, exception);
        }
    }

    private void ensureItemReserved(Long itemId) {
        Item item = getExistingItem(itemId);
        if (ItemStatus.RESERVED.equals(item.getStatus())) {
            return;
        }
        if (!ItemStatus.ON_SALE.equals(item.getStatus())) {
            throw new BusinessException(409, "商品状态异常，无法确认订单");
        }
        int updated = itemMapper.update(null, new LambdaUpdateWrapper<Item>()
                .eq(Item::getId, itemId)
                .eq(Item::getStatus, ItemStatus.ON_SALE)
                .set(Item::getStatus, ItemStatus.RESERVED));
        if (updated != 1) {
            throw new BusinessException(409, "商品状态异常，无法确认订单");
        }
    }

    private void restoreItemOnSale(Long itemId) {
        itemMapper.update(null, new LambdaUpdateWrapper<Item>()
                .eq(Item::getId, itemId)
                .eq(Item::getStatus, ItemStatus.RESERVED)
                .set(Item::getStatus, ItemStatus.ON_SALE));
    }

    private void markItemSold(Long itemId) {
        int updated = itemMapper.update(null, new LambdaUpdateWrapper<Item>()
                .eq(Item::getId, itemId)
                .in(Item::getStatus, ItemStatus.RESERVED, ItemStatus.ON_SALE)
                .set(Item::getStatus, ItemStatus.SOLD));
        if (updated != 1) {
            throw new BusinessException(409, "商品状态异常，无法完成订单");
        }
    }

    private Item getExistingItem(Long itemId) {
        Item item = itemMapper.selectById(itemId);
        if (item == null) {
            throw new BusinessException(404, "商品不存在");
        }
        return item;
    }

    private TradeOrder getOrder(Long orderId) {
        TradeOrder order = tradeOrderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(404, "订单不存在");
        }
        return order;
    }

    private TradeOrder getOrderForUpdate(Long orderId) {
        TradeOrder order = tradeOrderMapper.selectByIdForUpdate(orderId);
        if (order == null) {
            throw new BusinessException(404, "订单不存在");
        }
        return order;
    }

    private void requireAuthenticated(User currentUser) {
        if (currentUser == null) {
            throw new UnauthorizedException("请先登录");
        }
    }

    private void requireVerifiedBuyer(User currentUser) {
        requireAuthenticated(currentUser);
        if (!AuthStatus.VERIFIED.equals(currentUser.getAuthStatus())) {
            throw new AuthForbiddenException("仅完成校园认证的用户可以下单");
        }
    }

    private void requireSeller(TradeOrder order, User currentUser) {
        if (!Objects.equals(order.getSellerId(), currentUser.getId())) {
            throw new AuthForbiddenException("仅订单卖方可以执行该操作");
        }
    }

    private void requireBuyer(TradeOrder order, User currentUser) {
        if (!Objects.equals(order.getBuyerId(), currentUser.getId())) {
            throw new AuthForbiddenException("仅订单买方可以执行该操作");
        }
    }

    private void requireParticipant(TradeOrder order, User currentUser) {
        if (!isParticipant(order, currentUser)) {
            throw new AuthForbiddenException("仅订单买卖双方可以执行该操作");
        }
    }

    private boolean isParticipant(TradeOrder order, User currentUser) {
        return Objects.equals(order.getBuyerId(), currentUser.getId())
                || Objects.equals(order.getSellerId(), currentUser.getId());
    }

    private String participantRole(TradeOrder order, User currentUser) {
        return Objects.equals(order.getBuyerId(), currentUser.getId())
                ? ROLE_BUYER
                : ROLE_SELLER;
    }

    private String normalizeListRole(String role) {
        if (role == null || role.isBlank()) {
            throw new BusinessException(400, "role 必须为 buyer 或 seller");
        }
        String normalized = role.trim().toLowerCase(Locale.ROOT);
        if (!"buyer".equals(normalized) && !"seller".equals(normalized)) {
            throw new BusinessException(400, "role 必须为 buyer 或 seller");
        }
        return normalized;
    }

    private OrderStatus parseOptionalStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        return OrderStatus.parse(status);
    }

    private Long resolveCampusFilter(User currentUser, Long requestedCampusId) {
        if (UserRole.ADMIN.equals(currentUser.getRole())) {
            return requestedCampusId;
        }
        Long ownCampusId = currentUser.getCampusId();
        if (requestedCampusId != null
                && ownCampusId != null
                && !Objects.equals(requestedCampusId, ownCampusId)) {
            throw new AuthForbiddenException("仅可查看所属校区的订单");
        }
        return requestedCampusId == null ? ownCampusId : requestedCampusId;
    }

    private LocalDateTime parseOptionalDateTime(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim();
        try {
            return LocalDateTime.parse(normalized, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDateTime.parse(normalized, SPACE_DATE_TIME_FORMAT);
            } catch (DateTimeParseException exception) {
                throw new BusinessException(
                        400,
                        fieldName + " 格式应为 yyyy-MM-dd HH:mm:ss 或 ISO 时间"
                );
            }
        }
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

    private int scanBatchSize() {
        return Math.max(1, Math.min(1000, orderProperties.getScanBatchSize()));
    }

    private LocalDateTime normalizeDeliveryTime(LocalDateTime deliveryTime, LocalDateTime now) {
        LocalDateTime normalized = deliveryTime == null ? now : deliveryTime;
        if (normalized.isAfter(now.plusMinutes(5))) {
            throw new BusinessException(400, "交付时间不能晚于当前时间");
        }
        return normalized;
    }

    private String normalizeOptionalText(String value, String fieldName, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.length() > maxLength) {
            throw new BusinessException(400, fieldName + "不能超过 " + maxLength + " 个字符");
        }
        return normalized;
    }

    private String normalizeRequiredText(String value, String fieldName, int maxLength) {
        String normalized = normalizeOptionalText(value, fieldName, maxLength);
        if (normalized == null) {
            throw new BusinessException(400, fieldName + "不能为空");
        }
        return normalized;
    }

    private String generateOrderNo(LocalDateTime now) {
        String randomPart = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 10)
                .toUpperCase(Locale.ROOT);
        return "TR" + now.format(ORDER_NO_TIME_FORMAT) + randomPart;
    }

    private String lockKey(Long itemId) {
        return ORDER_LOCK_PREFIX + itemId;
    }

    private TradeOrderDTO toDto(TradeOrder order) {
        TradeOrderDTO dto = new TradeOrderDTO();
        fillDto(order, dto);
        return dto;
    }

    private void fillDto(TradeOrder order, TradeOrderDTO dto) {
        dto.setId(order.getId());
        dto.setOrderNo(order.getOrderNo());
        dto.setItemId(order.getItemId());
        dto.setBuyerId(order.getBuyerId());
        dto.setSellerId(order.getSellerId());
        dto.setCampusId(order.getCampusId());
        dto.setAmount(order.getAmount());
        dto.setDeliveryMethod(order.getDeliveryMethod());
        dto.setDeliveryInfo(order.getDeliveryInfo());
        dto.setBuyerDeliveryInfo(order.getBuyerDeliveryInfo());
        dto.setBuyerDeliveryTime(order.getBuyerDeliveryTime());
        dto.setStatus(order.getStatus());
        dto.setCancelReason(order.getCancelReason());
        dto.setRemark(order.getRemark());
        dto.setCreateTime(order.getCreateTime());
        dto.setConfirmTime(order.getConfirmTime());
        dto.setDeliverTime(order.getDeliverTime());
        dto.setCompleteTime(order.getCompleteTime());
    }

    private OrderItemDTO toOrderItemDto(Item item) {
        if (item == null) {
            return null;
        }
        OrderItemDTO dto = new OrderItemDTO();
        dto.setId(item.getId());
        dto.setSellerId(item.getSellerId());
        dto.setCampusId(item.getCampusId());
        dto.setTitle(item.getTitle());
        dto.setPrice(item.getPrice());
        dto.setStatus(item.getStatus());
        dto.setDeliveryMethod(item.getDeliveryMethod());
        dto.setCoverImage(firstImage(item.getImageUrls()));
        return dto;
    }

    private String firstImage(String imageUrls) {
        if (imageUrls == null || imageUrls.isBlank()) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(imageUrls);
            if (node.isArray()) {
                for (JsonNode element : node) {
                    if (element.isTextual()) {
                        return element.asText();
                    }
                }
                return null;
            }
            if (node.isTextual()) {
                return node.asText();
            }
        } catch (JsonProcessingException ignored) {
            return imageUrls;
        }
        return imageUrls;
    }

    private List<OrderTimelineDTO> loadTimeline(TradeOrder order) {
        List<TradeOrderTrace> traces = traceMapper.selectList(new LambdaQueryWrapper<TradeOrderTrace>()
                .eq(TradeOrderTrace::getOrderId, order.getId())
                .orderByAsc(TradeOrderTrace::getCreateTime)
                .orderByAsc(TradeOrderTrace::getId));
        if (traces == null || traces.isEmpty()) {
            return buildFallbackTimeline(order);
        }
        return traces.stream().map(this::toTimeline).toList();
    }

    private OrderTimelineDTO toTimeline(TradeOrderTrace trace) {
        String status = trace.getToStatus() != null
                ? trace.getToStatus()
                : trace.getFromStatus();
        return OrderTimelineDTO.builder()
                .status(status)
                .time(trace.getCreateTime())
                .action(trace.getAction())
                .operatorId(trace.getOperatorId())
                .operatorRole(trace.getOperatorRole())
                .description(trace.getDescription())
                .build();
    }

    private List<OrderTimelineDTO> buildFallbackTimeline(TradeOrder order) {
        List<OrderTimelineDTO> timeline = new ArrayList<>();
        timeline.add(OrderTimelineDTO.builder()
                .status(OrderStatus.PENDING_SELLER.name())
                .time(order.getCreateTime())
                .action("CREATE")
                .description("订单创建，等待卖家确认")
                .build());
        if (order.getConfirmTime() != null) {
            timeline.add(OrderTimelineDTO.builder()
                    .status(OrderStatus.TO_DELIVER.name())
                    .time(order.getConfirmTime())
                    .action("SELLER_CONFIRM")
                    .description("卖家已确认订单，等待交付")
                    .build());
        }
        if (order.getDeliverTime() != null) {
            timeline.add(OrderTimelineDTO.builder()
                    .status(OrderStatus.DELIVERING.name())
                    .time(order.getDeliverTime())
                    .action("SELLER_DELIVER")
                    .description("卖家已登记交付信息")
                    .build());
        }
        if (order.getCompleteTime() != null) {
            timeline.add(OrderTimelineDTO.builder()
                    .status(OrderStatus.COMPLETED.name())
                    .time(order.getCompleteTime())
                    .action("COMPLETE")
                    .description("买方已确认收货，交易完成")
                    .build());
        }
        if (OrderStatus.CANCELLED.name().equals(order.getStatus())) {
            timeline.add(OrderTimelineDTO.builder()
                    .status(OrderStatus.CANCELLED.name())
                    .action("CANCEL")
                    .description(appendReason("订单已取消", order.getCancelReason()))
                    .build());
        } else if (OrderStatus.AFTER_SALE.name().equals(order.getStatus())) {
            timeline.add(OrderTimelineDTO.builder()
                    .status(OrderStatus.AFTER_SALE.name())
                    .action("AFTER_SALE")
                    .description(appendReason("已发起售后或纠纷", order.getCancelReason()))
                    .build());
        }
        return timeline;
    }

    private String appendReason(String message, String reason) {
        if (reason == null || reason.isBlank()) {
            return message;
        }
        return message + "：" + reason;
    }
}
