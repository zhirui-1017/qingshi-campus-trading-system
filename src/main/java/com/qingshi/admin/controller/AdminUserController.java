package com.qingshi.admin.controller;

import com.qingshi.admin.dto.AdjustCreditRequest;
import com.qingshi.admin.dto.UpdateUserStatusRequest;
import com.qingshi.admin.service.AdminUserService;
import com.qingshi.auth.service.AuthService;
import com.qingshi.common.PageResult;
import com.qingshi.common.Result;
import com.qingshi.user.dto.UserDTO;
import com.qingshi.user.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/user")
@RequiredArgsConstructor
public class AdminUserController {

    private final AuthService authService;
    private final AdminUserService adminUserService;

    @GetMapping("/list")
    public Result<PageResult<UserDTO>> list(
            HttpServletRequest request,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        User currentUser = authService.currentUser(request);
        return Result.success(adminUserService.list(currentUser, keyword, status, page, size));
    }

    @PutMapping("/{id}/credit")
    public Result<UserDTO> adjustCredit(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody AdjustCreditRequest adjustRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(adminUserService.adjustCredit(currentUser, id, adjustRequest));
    }

    @PutMapping("/{id}/status")
    public Result<UserDTO> updateStatus(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserStatusRequest statusRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(adminUserService.updateStatus(currentUser, id, statusRequest));
    }
}
