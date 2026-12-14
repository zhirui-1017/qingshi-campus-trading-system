package com.qingshi.item.controller;

import com.qingshi.admin.service.AdminOperationLogService;
import com.qingshi.auth.service.AuthService;
import com.qingshi.common.PageResult;
import com.qingshi.common.Result;
import com.qingshi.item.dto.ItemDTO;
import com.qingshi.item.dto.ItemRejectRequest;
import com.qingshi.item.service.ItemService;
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
@RequestMapping("/api/admin/item")
@RequiredArgsConstructor
public class AdminItemController {

    private final AuthService authService;
    private final ItemService itemService;
    private final AdminOperationLogService operationLogService;

    @GetMapping("/pending")
    public Result<PageResult<ItemDTO>> pending(
            HttpServletRequest request,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        User currentUser = authService.currentUser(request);
        return Result.success(itemService.listPendingAudit(currentUser, page, size));
    }

    @PostMapping("/{id}/approve")
    public Result<ItemDTO> approve(HttpServletRequest request, @PathVariable Long id) {
        User currentUser = authService.currentUser(request);
        ItemDTO result = itemService.approve(currentUser, id);
        operationLogService.record(
                currentUser,
                "ITEM_APPROVE",
                "ITEM",
                id,
                "审核通过，status=" + result.getStatus().name()
        );
        return Result.success(result);
    }

    @PostMapping("/{id}/reject")
    public Result<ItemDTO> reject(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody ItemRejectRequest rejectRequest) {
        User currentUser = authService.currentUser(request);
        ItemDTO result = itemService.reject(currentUser, id, rejectRequest);
        operationLogService.record(
                currentUser,
                "ITEM_REJECT",
                "ITEM",
                id,
                "审核驳回，status=" + result.getStatus().name()
                        + "，reason=" + rejectRequest.getReason()
        );
        return Result.success(result);
    }

    @PostMapping("/{id}/takedown")
    public Result<ItemDTO> takedown(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody ItemRejectRequest takedownRequest) {
        User currentUser = authService.currentUser(request);
        ItemDTO result = itemService.takedown(currentUser, id, takedownRequest);
        operationLogService.record(
                currentUser,
                "ITEM_TAKEDOWN",
                "ITEM",
                id,
                "违规下架，status=" + result.getStatus().name()
                        + "，reason=" + takedownRequest.getReason()
        );
        return Result.success(result);
    }
}
