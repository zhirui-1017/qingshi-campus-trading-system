package com.qingshi.item.domain;

public enum DeliveryMethod {
    CAMPUS_MEET("校内面交"),
    SELF_PICKUP("买家自提"),
    DORM_DELIVERY("校内送达");

    private final String label;

    DeliveryMethod(String label) {
        this.label = label;
    }

    public String getCode() {
        return name();
    }

    public String getLabel() {
        return label;
    }

    public static boolean isValidCode(String code) {
        if (code == null) {
            return false;
        }
        for (DeliveryMethod value : values()) {
            if (value.name().equals(code)) {
                return true;
            }
        }
        return false;
    }
}
