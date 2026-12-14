package com.qingshi.auth.exception;

import com.qingshi.common.BusinessException;

public class LoginAttemptLimitException extends BusinessException {

    public LoginAttemptLimitException() {
        super(42901, "登录失败次数已达到 5 次，请 15 分钟后再试");
    }
}
