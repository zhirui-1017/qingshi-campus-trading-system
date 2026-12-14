package com.qingshi.admin.controller;

import com.qingshi.admin.dto.AdminCampusRequest;
import com.qingshi.admin.service.AdminCampusService;
import com.qingshi.auth.service.AuthService;
import com.qingshi.common.Result;
import com.qingshi.item.dto.CampusDTO;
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
@RequestMapping("/api/admin/campus")
@RequiredArgsConstructor
public class AdminCampusController {

    private final AuthService authService;
    private final AdminCampusService adminCampusService;

    @GetMapping
    public Result<List<CampusDTO>> list(HttpServletRequest request) {
        User currentUser = authService.currentUser(request);
        return Result.success(adminCampusService.list(currentUser));
    }

    @GetMapping("/{id}")
    public Result<CampusDTO> getById(HttpServletRequest request, @PathVariable Long id) {
        User currentUser = authService.currentUser(request);
        return Result.success(adminCampusService.getById(currentUser, id));
    }

    @PostMapping
    public Result<CampusDTO> create(
            HttpServletRequest request,
            @Valid @RequestBody AdminCampusRequest campusRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(adminCampusService.create(currentUser, campusRequest));
    }

    @PutMapping("/{id}")
    public Result<CampusDTO> update(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody AdminCampusRequest campusRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(adminCampusService.update(currentUser, id, campusRequest));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(HttpServletRequest request, @PathVariable Long id) {
        User currentUser = authService.currentUser(request);
        adminCampusService.delete(currentUser, id);
        return Result.success();
    }
}
