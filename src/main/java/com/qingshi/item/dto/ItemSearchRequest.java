package com.qingshi.item.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ItemSearchRequest {

    @Size(max = 128, message = "关键词不能超过 128 个字符")
    private String keyword;

    @Positive(message = "分类 ID 必须大于 0")
    private Long categoryId;

    @Positive(message = "校区 ID 必须大于 0")
    private Long campusId;

    @DecimalMin(value = "0.00", message = "最低价格不能小于 0")
    private BigDecimal minPrice;

    @DecimalMin(value = "0.00", message = "最高价格不能小于 0")
    private BigDecimal maxPrice;

    @Size(max = 32, message = "成色不能超过 32 个字符")
    private String condition;

    @Size(max = 32, message = "交付方式不能超过 32 个字符")
    private String deliveryMethod;

    private String sort;

    @Min(value = 1, message = "页码必须大于 0")
    private Integer page = 1;

    @Min(value = 1, message = "每页数量必须大于 0")
    @Max(value = 100, message = "每页数量不能超过 100")
    private Integer size = 10;
}
