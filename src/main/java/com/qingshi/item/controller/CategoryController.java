package com.qingshi.item.controller;

import com.qingshi.item.dto.CategoryDTO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/categories")
public class CategoryController {

    @GetMapping("/{id}")
    public CategoryDTO getById(@PathVariable Long id) {
        return null;
    }
}
