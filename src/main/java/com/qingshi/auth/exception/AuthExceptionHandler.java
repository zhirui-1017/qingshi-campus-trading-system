package com.qingshi.auth.exception;

import com.qingshi.common.Result;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class AuthExceptionHandler {

    @ExceptionHandler(UnauthorizedException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public Result<Void> handleUnauthorized(UnauthorizedException exception) {
        return Result.error(exception.getCode(), exception.getMessage());
    }

    @ExceptionHandler(AuthForbiddenException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public Result<Void> handleForbidden(AuthForbiddenException exception) {
        return Result.error(exception.getCode(), exception.getMessage());
    }

    @ExceptionHandler(LoginAttemptLimitException.class)
    @ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
    public Result<Void> handleLoginAttemptLimit(LoginAttemptLimitException exception) {
        return Result.error(exception.getCode(), exception.getMessage());
    }
}
