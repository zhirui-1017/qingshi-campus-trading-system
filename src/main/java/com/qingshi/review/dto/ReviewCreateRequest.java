package com.qingshi.review.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class ReviewCreateRequest {

    @NotNull(message = "订单 ID 不能为空")
    private Long orderId;

    @NotNull(message = "评分不能为空")
    @Min(value = 1, message = "评分必须在 1 到 5 之间")
    @Max(value = 5, message = "评分必须在 1 到 5 之间")
    private Integer rating;

    @Valid
    @Size(max = 5, message = "评价标签最多 5 个")
    private List<@NotBlank(message = "评价标签不能为空")
                 @Size(max = 32, message = "单个评价标签不能超过 32 个字符") String> tags;

    @Size(max = 1000, message = "评价内容不能超过 1000 个字符")
    private String content;
}
