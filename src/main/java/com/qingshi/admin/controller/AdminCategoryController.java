package com.qingshi.admin.controller;

import com.qingshi.admin.dto.AdminCategoryRequest;
import com.qingshi.admin.service.AdminCategoryService;
import com.qingshi.auth.service.AuthService;
import com.qingshi.common.Result;
import com.qingshi.item.dto.CategoryDTO;
import com.qingshi.user.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/category")
@RequiredArgsConstructor
public class AdminCategoryController {

    private final AuthService authService;
    private final AdminCategoryService adminCategoryService;

    @GetMapping
    public Result<List<CategoryDTO>> list(HttpServletRequest request) {
        User currentUser = authService.currentUser(request);
        return Result.success(adminCategoryService.list(currentUser));
    }

    @GetMapping("/{id}")
    public Result<CategoryDTO> getById(HttpServletRequest request, @PathVariable Long id) {
        User currentUser = authService.currentUser(request);
        return Result.success(adminCategoryService.getById(currentUser, id));
    }

    @PostMapping
    public Result<CategoryDTO> create(
            HttpServletRequest request,
            @Valid @RequestBody AdminCategoryRequest categoryRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(adminCategoryService.create(currentUser, categoryRequest));
    }

    @PutMapping("/{id}")
    public Result<CategoryDTO> update(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody AdminCategoryRequest categoryRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(adminCategoryService.update(currentUser, id, categoryRequest));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(HttpServletRequest request, @PathVariable Long id) {
        User currentUser = authService.currentUser(request);
        adminCategoryService.delete(currentUser, id);
        return Result.success();
    }
}
