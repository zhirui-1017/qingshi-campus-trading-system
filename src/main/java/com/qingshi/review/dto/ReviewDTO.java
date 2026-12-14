package com.qingshi.review.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class ReviewDTO {

    private Long id;
    private Long orderId;
    private Long reviewerId;
    private String reviewerNickname;
    private String reviewerAvatarUrl;
    private Long revieweeId;
    private Integer rating;
    private List<String> tags;
    private String content;
    private String displayStatus;
    private LocalDateTime createdAt;
}
