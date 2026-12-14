package com.qingshi.order.controller;

import com.qingshi.order.dto.TradeOrderDTO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/orders")
public class TradeOrderController {

    @GetMapping("/{id}")
    public TradeOrderDTO getById(@PathVariable Long id) {
        return null;
    }
}
