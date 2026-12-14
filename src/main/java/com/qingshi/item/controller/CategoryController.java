package com.qingshi.item.controller;

import com.qingshi.common.Result;
import com.qingshi.item.dto.CategoryDTO;
import com.qingshi.item.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping({"/api/category", "/categories"})
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping
    public Result<List<CategoryDTO>> list() {
        return Result.success(categoryService.listEnabled());
    }

    @GetMapping("/{id}")
    public Result<CategoryDTO> getById(@PathVariable Long id) {
        return Result.success(categoryService.getById(id));
    }
}
