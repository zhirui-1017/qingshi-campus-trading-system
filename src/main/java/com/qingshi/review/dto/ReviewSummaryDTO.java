package com.qingshi.review.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ReviewSummaryDTO {

    private Long userId;
    private BigDecimal averageRating;
    private Long reviewCount;
}
