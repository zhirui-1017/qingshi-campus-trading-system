package com.qingshi.user.controller;

import com.qingshi.auth.service.AuthService;
import com.qingshi.auth.dto.SmsCodeRequest;
import com.qingshi.auth.dto.SmsCodeResponse;
import com.qingshi.common.Result;
import com.qingshi.user.dto.ContactUpdateRequest;
import com.qingshi.user.dto.ProfileUpdateRequest;
import com.qingshi.user.dto.UserDTO;
import com.qingshi.user.entity.User;
import com.qingshi.user.service.UserProfileService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserProfileController {

    private final AuthService authService;
    private final UserProfileService userProfileService;

    @GetMapping("/me")
    public Result<UserDTO> me(HttpServletRequest request) {
        User currentUser = authService.currentUser(request);
        return Result.success(userProfileService.getProfile(currentUser));
    }

    @PutMapping("/profile")
    public Result<UserDTO> updateProfile(
            HttpServletRequest request,
            @Valid @RequestBody ProfileUpdateRequest updateRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(userProfileService.updateProfile(currentUser, updateRequest));
    }

    @PostMapping("/contact/sms-code")
    public Result<SmsCodeResponse> sendContactSmsCode(
            HttpServletRequest request,
            @Valid @RequestBody SmsCodeRequest smsCodeRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(userProfileService.sendPhoneBindCode(currentUser, smsCodeRequest));
    }

    @PutMapping("/contact")
    public Result<UserDTO> updateContact(
            HttpServletRequest request,
            @Valid @RequestBody ContactUpdateRequest contactUpdateRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(userProfileService.updateContact(currentUser, contactUpdateRequest));
    }
}
