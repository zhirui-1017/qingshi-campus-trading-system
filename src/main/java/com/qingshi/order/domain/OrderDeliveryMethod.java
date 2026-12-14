package com.qingshi.order.domain;

import com.qingshi.common.BusinessException;

import java.util.Locale;

public enum OrderDeliveryMethod {
    FACE_TO_FACE,
    EXPRESS;

    public static String normalize(String value) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(400, "交付方式不能为空");
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        try {
            return OrderDeliveryMethod.valueOf(normalized).name();
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(400, "交付方式仅支持 FACE_TO_FACE 或 EXPRESS");
        }
    }
}
