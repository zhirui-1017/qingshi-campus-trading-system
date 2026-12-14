package com.qingshi.user.domain;

import lombok.Getter;

@Getter
public enum CreditLevel {

    EXCELLENT("优秀", 180),
    GOOD("良好", 140),
    NORMAL("正常", 100),
    WARNING("待提升", 60),
    RISK("风险", 0);

    private final String label;
    private final int minScore;

    CreditLevel(String label, int minScore) {
        this.label = label;
        this.minScore = minScore;
    }

    public static CreditLevel fromScore(Integer score) {
        int safeScore = score == null ? 100 : Math.max(0, Math.min(200, score));
        for (CreditLevel level : values()) {
            if (safeScore >= level.minScore) {
                return level;
            }
        }
        return RISK;
    }
}
