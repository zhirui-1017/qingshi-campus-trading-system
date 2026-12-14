package com.qingshi.auth.exception;

import com.qingshi.common.BusinessException;

public class UnauthorizedException extends BusinessException {

    public UnauthorizedException(String message) {
        super(401, message);
    }
}
