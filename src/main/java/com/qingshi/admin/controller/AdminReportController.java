package com.qingshi.admin.controller;

import com.qingshi.auth.service.AuthService;
import com.qingshi.common.PageResult;
import com.qingshi.common.Result;
import com.qingshi.report.dto.HandleReportRequest;
import com.qingshi.report.dto.ReportDTO;
import com.qingshi.report.service.ReportService;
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
@RequestMapping("/api/admin/report")
@RequiredArgsConstructor
public class AdminReportController {

    private final AuthService authService;
    private final ReportService reportService;

    @GetMapping("/list")
    public Result<PageResult<ReportDTO>> list(
            HttpServletRequest request,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        User currentUser = authService.currentUser(request);
        return Result.success(reportService.listForAdmin(currentUser, status, page, size));
    }

    @PostMapping("/{id}/handle")
    public Result<ReportDTO> handle(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody HandleReportRequest handleRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(reportService.handle(currentUser, id, handleRequest));
    }
}
