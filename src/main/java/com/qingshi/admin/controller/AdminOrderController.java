package com.qingshi.admin.controller;

import com.qingshi.admin.dto.ResolveOrderRequest;
import com.qingshi.admin.service.AdminOrderService;
import com.qingshi.auth.service.AuthService;
import com.qingshi.common.PageResult;
import com.qingshi.common.Result;
import com.qingshi.order.dto.TradeOrderDTO;
import com.qingshi.user.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/order")
@RequiredArgsConstructor
public class AdminOrderController {

    private final AuthService authService;
    private final AdminOrderService adminOrderService;

    @GetMapping("/list")
    public Result<PageResult<TradeOrderDTO>> list(
            HttpServletRequest request,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        User currentUser = authService.currentUser(request);
        return Result.success(adminOrderService.list(currentUser, status, page, size));
    }

    @PostMapping("/{id}/resolve")
    public Result<TradeOrderDTO> resolve(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody ResolveOrderRequest resolveRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(adminOrderService.resolve(currentUser, id, resolveRequest));
    }
}
