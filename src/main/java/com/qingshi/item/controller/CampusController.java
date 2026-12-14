package com.qingshi.item.controller;

import com.qingshi.common.Result;
import com.qingshi.item.dto.CampusDTO;
import com.qingshi.item.service.CampusService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/campus")
@RequiredArgsConstructor
public class CampusController {

    private final CampusService campusService;

    @GetMapping
    public Result<List<CampusDTO>> list() {
        return Result.success(campusService.listEnabled());
    }
}
