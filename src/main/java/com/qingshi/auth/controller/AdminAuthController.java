package com.qingshi.auth.controller;

import com.qingshi.auth.dto.AuthApplyDTO;
import com.qingshi.auth.dto.RejectRequest;
import com.qingshi.auth.service.AuthService;
import com.qingshi.common.Result;
import com.qingshi.user.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/auth")
@RequiredArgsConstructor
public class AdminAuthController {

    private final AuthService authService;

    @GetMapping("/pending")
    public Result<List<AuthApplyDTO>> pending(HttpServletRequest request) {
        User currentUser = authService.currentUser(request);
        return Result.success(authService.listPending(currentUser));
    }

    @PostMapping("/{id}/approve")
    public Result<Void> approve(HttpServletRequest request, @PathVariable Long id) {
        User currentUser = authService.currentUser(request);
        authService.approve(currentUser, id, request);
        return Result.success();
    }

    @PostMapping("/{id}/reject")
    public Result<Void> reject(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody RejectRequest rejectRequest) {
        User currentUser = authService.currentUser(request);
        authService.reject(currentUser, id, rejectRequest, request);
        return Result.success();
    }
}
