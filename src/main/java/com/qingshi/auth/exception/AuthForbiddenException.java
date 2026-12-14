package com.qingshi.auth.exception;

import com.qingshi.common.BusinessException;

public class AuthForbiddenException extends BusinessException {

    public AuthForbiddenException(String message) {
        super(403, message);
    }
}
