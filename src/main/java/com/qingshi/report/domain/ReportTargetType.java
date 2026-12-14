package com.qingshi.report.domain;

import com.qingshi.common.BusinessException;

import java.util.Locale;

public enum ReportTargetType {
    ITEM,
    USER,
    MESSAGE;

    public static ReportTargetType parse(String value) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(400, "举报对象类型不能为空");
        }
        try {
            return ReportTargetType.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(400, "targetType 仅支持 ITEM、USER、MESSAGE");
        }
    }
}
