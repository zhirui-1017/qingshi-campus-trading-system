package com.qingshi.user.controller;

import com.qingshi.user.dto.CreditLogDTO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/credit-logs")
public class CreditLogController {

    @GetMapping("/{id}")
    public CreditLogDTO getById(@PathVariable Long id) {
        return null;
    }
}
