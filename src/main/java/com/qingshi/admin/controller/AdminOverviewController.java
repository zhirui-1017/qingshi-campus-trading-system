package com.qingshi.admin.controller;

import com.qingshi.admin.dto.AdminOverviewDTO;
import com.qingshi.admin.service.AdminService;
import com.qingshi.auth.service.AuthService;
import com.qingshi.common.Result;
import com.qingshi.user.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/stats")
@RequiredArgsConstructor
public class AdminOverviewController {

    private final AuthService authService;
    private final AdminService adminService;

    @GetMapping("/overview")
    public Result<AdminOverviewDTO> overview(HttpServletRequest request) {
        User currentUser = authService.currentUser(request);
        return Result.success(adminService.getOverview(currentUser));
    }
}
