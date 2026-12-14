package com.qingshi.review.controller;

import com.qingshi.review.dto.ReviewDTO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/reviews")
public class ReviewController {

    @GetMapping("/{id}")
    public ReviewDTO getById(@PathVariable Long id) {
        return null;
    }
}
