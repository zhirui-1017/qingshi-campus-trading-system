package com.qingshi.report.domain;

import com.qingshi.common.BusinessException;

import java.util.Locale;

public enum ReportAction {
    IGNORE,
    WARN,
    TAKEDOWN,
    LIMIT,
    BAN;

    public static ReportAction parse(String value) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(400, "处理动作不能为空");
        }
        try {
            return ReportAction.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(400, "action 仅支持 IGNORE、WARN、TAKEDOWN、LIMIT、BAN");
        }
    }
}
