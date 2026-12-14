package com.qingshi.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.qingshi.admin.dto.ResolveOrderRequest;
import com.qingshi.auth.service.InputSafetyService;
import com.qingshi.common.BusinessException;
import com.qingshi.common.PageResult;
import com.qingshi.item.entity.Item;
import com.qingshi.item.entity.ItemStatus;
import com.qingshi.item.mapper.ItemMapper;
import com.qingshi.order.domain.OrderStatus;
import com.qingshi.order.dto.TradeOrderDTO;
import com.qingshi.order.entity.TradeOrder;
import com.qingshi.order.entity.TradeOrderTrace;
import com.qingshi.order.mapper.TradeOrderMapper;
import com.qingshi.order.mapper.TradeOrderTraceMapper;
import com.qingshi.order.service.OrderStateMachine;
import com.qingshi.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AdminOrderService {

    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_PAGE_SIZE = 100;
    private static final String ROLE_ADMIN = "ADMIN";

    private final AdminService adminService;
    private final TradeOrderMapper tradeOrderMapper;
    private final TradeOrderTraceMapper traceMapper;
    private final ItemMapper itemMapper;
    private final OrderStateMachine orderStateMachine;
    private final AdminOperationLogService operationLogService;
    private final InputSafetyService inputSafetyService;

    @Transactional(readOnly = true)
    public PageResult<TradeOrderDTO> list(
            User currentUser,
            String status,
            Integer page,
            Integer size) {
        adminService.requireAdmin(currentUser);
        int pageNumber = normalizePage(page);
        int pageSize = normalizeSize(size);

        LambdaQueryWrapper<TradeOrder> query = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank()) {
            query.eq(TradeOrder::getStatus, OrderStatus.parse(status).name());
        }
        query.orderByDesc(TradeOrder::getCreateTime)
                .orderByDesc(TradeOrder::getId);

        Page<TradeOrder> pageResult = tradeOrderMapper.selectPage(
                new Page<>(pageNumber, pageSize),
                query
        );
        if (pageResult == null) {
            return PageResult.of(List.of(), 0, pageNumber, pageSize);
        }
        List<TradeOrderDTO> records = pageResult.getRecords() == null
                ? List.of()
                : pageResult.getRecords().stream().map(this::toDto).toList();
        return PageResult.of(
                records,
                pageResult.getTotal(),
                pageResult.getCurrent() > 0 ? pageResult.getCurrent() : pageNumber,
                pageResult.getSize() > 0 ? pageResult.getSize() : pageSize
        );
    }

    @Transactional
    public TradeOrderDTO resolve(
            User currentUser,
            Long orderId,
            ResolveOrderRequest request) {
        adminService.requireAdmin(currentUser);
        if (request == null) {
            throw new BusinessException(400, "纠纷处理参数不能为空");
        }
        OrderStatus targetStatus = parseResolution(request.getResult());
        String remark = normalizeRequiredText(request.getRemark(), "处理说明", 1000);
        inputSafetyService.assertSafeText(remark, "处理说明");

        TradeOrder order = tradeOrderMapper.selectByIdForUpdate(orderId);
        if (order == null) {
            throw new BusinessException(404, "订单不存在");
        }
        if (!OrderStatus.AFTER_SALE.name().equals(order.getStatus())) {
            throw new BusinessException(409, "只有 AFTER_SALE 纠纷订单可以处理");
        }

        String fromStatus = order.getStatus();
        orderStateMachine.transition(order, targetStatus);
        LocalDateTime now = LocalDateTime.now();
        if (targetStatus == OrderStatus.COMPLETED) {
            order.setCompleteTime(now);
            markItemSoldIfPossible(order.getItemId());
            tradeOrderMapper.updateById(order);
        } else {
            restoreReservedItem(order.getItemId());
            tradeOrderMapper.update(
                    null,
                    new LambdaUpdateWrapper<TradeOrder>()
                            .eq(TradeOrder::getId, order.getId())
                            .eq(TradeOrder::getStatus, OrderStatus.AFTER_SALE.name())
                            .set(TradeOrder::getStatus, OrderStatus.CANCELLED.name())
                            .set(TradeOrder::getCompleteTime, null)
            );
            order.setCompleteTime(null);
        }
        recordTrace(order, currentUser, fromStatus, targetStatus, remark, now);

        operationLogService.record(
                currentUser,
                "ORDER_DISPUTE_RESOLVE",
                "TRADE_ORDER",
                orderId,
                "result=" + targetStatus.name() + ", remark=" + remark
        );
        return toDto(order);
    }

    private void markItemSoldIfPossible(Long itemId) {
        itemMapper.update(
                null,
                new LambdaUpdateWrapper<Item>()
                        .eq(Item::getId, itemId)
                        .in(Item::getStatus, ItemStatus.ON_SALE, ItemStatus.RESERVED)
                        .set(Item::getStatus, ItemStatus.SOLD)
        );
    }

    private void restoreReservedItem(Long itemId) {
        itemMapper.update(
                null,
                new LambdaUpdateWrapper<Item>()
                        .eq(Item::getId, itemId)
                        .eq(Item::getStatus, ItemStatus.RESERVED)
                        .set(Item::getStatus, ItemStatus.ON_SALE)
        );
    }

    private void recordTrace(
            TradeOrder order,
            User currentUser,
            String fromStatus,
            OrderStatus targetStatus,
            String remark,
            LocalDateTime now) {
        TradeOrderTrace trace = new TradeOrderTrace();
        trace.setOrderId(order.getId());
        trace.setOperatorId(currentUser.getId());
        trace.setOperatorRole(ROLE_ADMIN);
        trace.setAction("ADMIN_RESOLVE");
        trace.setFromStatus(fromStatus);
        trace.setToStatus(targetStatus.name());
        trace.setDescription(truncate(
                "管理员处理纠纷，结果=" + targetStatus.name() + "，说明=" + remark,
                1000
        ));
        trace.setCreateTime(now);
        traceMapper.insert(trace);
    }

    private OrderStatus parseResolution(String result) {
        if (result == null || result.isBlank()) {
            throw new BusinessException(400, "纠纷处理结果不能为空");
        }
        String normalized = result.trim().toUpperCase(Locale.ROOT);
        if (OrderStatus.COMPLETED.name().equals(normalized)) {
            return OrderStatus.COMPLETED;
        }
        if (OrderStatus.CANCELLED.name().equals(normalized)) {
            return OrderStatus.CANCELLED;
        }
        throw new BusinessException(400, "result 仅支持 COMPLETED 或 CANCELLED");
    }

    private TradeOrderDTO toDto(TradeOrder order) {
        TradeOrderDTO dto = new TradeOrderDTO();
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
        return dto;
    }

    private String normalizeRequiredText(String value, String fieldName, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(400, fieldName + "不能为空");
        }
        String normalized = value.trim();
        if (normalized.length() > maxLength) {
            throw new BusinessException(400, fieldName + "不能超过 " + maxLength + " 个字符");
        }
        return normalized;
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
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
}
