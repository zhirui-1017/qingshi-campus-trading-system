package com.qingshi.user.controller;

import com.qingshi.user.dto.MessageDTO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/messages")
public class MessageController {

    @GetMapping("/{id}")
    public MessageDTO getById(@PathVariable Long id) {
        return null;
    }
}
