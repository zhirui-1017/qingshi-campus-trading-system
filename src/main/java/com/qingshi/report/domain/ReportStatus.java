package com.qingshi.report.domain;

import com.qingshi.common.BusinessException;

import java.util.Locale;

public enum ReportStatus {
    PENDING,
    HANDLED;

    public static ReportStatus parse(String value) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(400, "举报状态不能为空");
        }
        try {
            return ReportStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(400, "举报状态仅支持 PENDING、HANDLED");
        }
    }
}
