package com.qingshi.order.domain;

import com.qingshi.common.BusinessException;

import java.util.Locale;

public enum OrderStatus {
    PENDING_SELLER,
    TO_DELIVER,
    DELIVERING,
    COMPLETED,
    CANCELLED,
    AFTER_SALE;

    public boolean isActive() {
        return this == PENDING_SELLER
                || this == TO_DELIVER
                || this == DELIVERING
                || this == AFTER_SALE;
    }

    public static OrderStatus parse(String value) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(400, "订单状态不能为空");
        }
        try {
            return OrderStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(400, "无效的订单状态");
        }
    }

    public static OrderStatus fromStored(String value) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(409, "订单状态异常");
        }
        try {
            return OrderStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(409, "订单状态异常");
        }
    }
}
