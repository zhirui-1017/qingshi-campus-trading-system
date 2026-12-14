package com.qingshi.review.controller;

import com.qingshi.auth.service.AuthService;
import com.qingshi.common.Result;
import com.qingshi.review.dto.ReviewCreateRequest;
import com.qingshi.review.dto.ReviewDTO;
import com.qingshi.review.dto.UserCreditDTO;
import com.qingshi.review.service.ReviewService;
import com.qingshi.user.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/review")
@RequiredArgsConstructor
public class ReviewController {

    private final AuthService authService;
    private final ReviewService reviewService;

    @PostMapping
    public Result<ReviewDTO> create(
            HttpServletRequest request,
            @Valid @RequestBody ReviewCreateRequest createRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(reviewService.create(currentUser, createRequest));
    }

    @GetMapping("/user/{userId}")
    public Result<UserCreditDTO> userCredit(
            @PathVariable Long userId,
            @RequestParam(required = false) Integer limit) {
        return Result.success(reviewService.getUserCredit(userId, limit));
    }
}
