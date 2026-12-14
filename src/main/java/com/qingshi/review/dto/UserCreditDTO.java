package com.qingshi.review.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class UserCreditDTO {

    private Long userId;
    private String nickname;
    private String avatarUrl;
    private Integer creditScore;
    private String authStatus;
    private Boolean certified;
    private String creditLevel;
    private String creditLevelLabel;
    private BigDecimal averageRating;
    private Long reviewCount;
    private List<ReviewDTO> recentReviews;
}
