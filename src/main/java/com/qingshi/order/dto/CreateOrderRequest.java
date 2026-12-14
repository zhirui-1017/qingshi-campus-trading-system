package com.qingshi.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateOrderRequest {

    @NotNull(message = "商品 ID 不能为空")
    @Positive(message = "商品 ID 必须大于 0")
    private Long itemId;

    @NotBlank(message = "交付方式不能为空")
    @Size(max = 32, message = "交付方式不能超过 32 个字符")
    private String deliveryMethod;

    @Size(max = 512, message = "备注不能超过 512 个字符")
    private String remark;
}
