package com.qingshi.auth.domain;

public final class AuthStatus {

    public static final String UNVERIFIED = "UNVERIFIED";
    public static final String PENDING = "PENDING";
    public static final String VERIFIED = "VERIFIED";
    public static final String REJECTED = "REJECTED";

    private AuthStatus() {
    }
}
