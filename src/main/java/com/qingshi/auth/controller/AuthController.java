package com.qingshi.auth.controller;

import com.qingshi.auth.dto.ChangePasswordRequest;
import com.qingshi.auth.dto.LoginRecordDTO;
import com.qingshi.auth.dto.LoginRequest;
import com.qingshi.auth.dto.LoginResponse;
import com.qingshi.auth.dto.PasswordLoginRequest;
import com.qingshi.auth.dto.PhoneLoginRequest;
import com.qingshi.auth.dto.SmsCodeRequest;
import com.qingshi.auth.dto.SmsCodeResponse;
import com.qingshi.auth.dto.VerificationApplyRequest;
import com.qingshi.auth.service.AuthService;
import com.qingshi.common.Result;
import com.qingshi.user.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public Result<LoginResponse> login(
            HttpServletRequest request,
            @Valid @RequestBody LoginRequest loginRequest) {
        return Result.success(authService.loginWechat(loginRequest, request));
    }

    @PostMapping("/sms-code")
    public Result<SmsCodeResponse> sendSmsCode(@Valid @RequestBody SmsCodeRequest smsCodeRequest) {
        return Result.success(authService.sendLoginSmsCode(smsCodeRequest));
    }

    @PostMapping("/login/phone")
    public Result<LoginResponse> loginPhone(
            HttpServletRequest request,
            @Valid @RequestBody PhoneLoginRequest phoneLoginRequest) {
        return Result.success(authService.loginPhone(phoneLoginRequest, request));
    }

    @PostMapping("/login/password")
    public Result<LoginResponse> loginPassword(
            HttpServletRequest request,
            @Valid @RequestBody PasswordLoginRequest passwordLoginRequest) {
        return Result.success(authService.loginPassword(passwordLoginRequest, request));
    }

    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest request) {
        authService.logout(request);
        return Result.success();
    }

    @PutMapping("/password")
    public Result<Void> changePassword(
            HttpServletRequest request,
            @Valid @RequestBody ChangePasswordRequest passwordRequest) {
        User currentUser = authService.currentUser(request);
        authService.changePassword(currentUser, passwordRequest, request);
        return Result.success();
    }

    @GetMapping("/login-records")
    public Result<List<LoginRecordDTO>> loginRecords(
            HttpServletRequest request,
            @RequestParam(defaultValue = "20") int limit) {
        User currentUser = authService.currentUser(request);
        return Result.success(authService.loginRecords(currentUser, limit));
    }

    @PostMapping("/verify")
    public Result<Void> verify(
            HttpServletRequest request,
            @Valid @RequestBody VerificationApplyRequest verificationRequest) {
        User currentUser = authService.currentUser(request);
        authService.submitVerification(currentUser, verificationRequest);
        return Result.success();
    }
}
