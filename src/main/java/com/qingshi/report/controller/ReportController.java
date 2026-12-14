package com.qingshi.report.controller;

import com.qingshi.auth.service.AuthService;
import com.qingshi.common.PageResult;
import com.qingshi.common.Result;
import com.qingshi.report.dto.ReportDTO;
import com.qingshi.report.dto.SubmitReportRequest;
import com.qingshi.report.service.ReportService;
import com.qingshi.user.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/report")
@RequiredArgsConstructor
public class ReportController {

    private final AuthService authService;
    private final ReportService reportService;

    @PostMapping
    public Result<ReportDTO> submit(
            HttpServletRequest request,
            @Valid @RequestBody SubmitReportRequest submitRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(reportService.submit(currentUser, submitRequest));
    }

    @GetMapping("/my")
    public Result<PageResult<ReportDTO>> myReports(
            HttpServletRequest request,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        User currentUser = authService.currentUser(request);
        return Result.success(reportService.listMine(currentUser, page, size));
    }
}
