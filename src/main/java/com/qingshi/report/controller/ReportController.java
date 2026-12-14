package com.qingshi.report.controller;

import com.qingshi.report.dto.ReportDTO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/reports")
public class ReportController {

    @GetMapping("/{id}")
    public ReportDTO getById(@PathVariable Long id) {
        return null;
    }
}
