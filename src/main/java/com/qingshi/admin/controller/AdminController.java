package com.qingshi.admin.controller;

import com.qingshi.admin.dto.AdminDTO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin")
public class AdminController {

    @GetMapping("/{id}")
    public AdminDTO getById(@PathVariable Long id) {
        return null;
    }
}
