package com.qingshi.order.service;

import com.qingshi.common.BusinessException;
import com.qingshi.order.domain.OrderStatus;
import com.qingshi.order.entity.TradeOrder;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

@Component
public class OrderStateMachine {

    private static final Map<OrderStatus, Set<OrderStatus>> TRANSITIONS = Map.of(
            OrderStatus.PENDING_SELLER, Set.of(
                    OrderStatus.TO_DELIVER,
                    OrderStatus.CANCELLED,
                    OrderStatus.AFTER_SALE
            ),
            OrderStatus.TO_DELIVER, Set.of(
                    OrderStatus.DELIVERING,
                    OrderStatus.COMPLETED,
                    OrderStatus.CANCELLED,
                    OrderStatus.AFTER_SALE
            ),
            OrderStatus.DELIVERING, Set.of(
                    OrderStatus.COMPLETED,
                    OrderStatus.AFTER_SALE
            ),
            OrderStatus.COMPLETED, Set.of(
                    OrderStatus.AFTER_SALE
            ),
            OrderStatus.CANCELLED, Set.of(),
            OrderStatus.AFTER_SALE, Set.of(
                    OrderStatus.COMPLETED,
                    OrderStatus.CANCELLED
            )
    );

    public void transition(TradeOrder order, OrderStatus target) {
        OrderStatus source = OrderStatus.fromStored(order.getStatus());
        Set<OrderStatus> allowedTargets = TRANSITIONS.getOrDefault(source, Set.of());
        if (!allowedTargets.contains(target)) {
            throw new BusinessException(
                    409,
                    "订单当前状态为 " + source.name() + "，不能流转为 " + target.name()
            );
        }
        order.setStatus(target.name());
    }

    public void requireStatus(TradeOrder order, Set<OrderStatus> allowed, String message) {
        OrderStatus source = OrderStatus.fromStored(order.getStatus());
        if (!allowed.contains(source)) {
            throw new BusinessException(409, message);
        }
    }
}
