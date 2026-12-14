package com.qingshi.review.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ReviewDTO {

    private Long id;

    @NotNull
    private Long orderId;

    @NotNull
    private Long reviewerId;

    @NotNull
    private Long revieweeId;

    @NotNull
    @Min(1)
    @Max(5)
    private Integer rating;

    @Size(max = 512)
    private String tags;

    @Size(max = 1000)
    private String content;

    private String displayStatus;

    @Size(max = 1000)
    private String appealContent;

    private LocalDateTime createdAt;
}
