package com.qingshi.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class DeliverOrderRequest {

    @NotBlank(message = "交付信息不能为空")
    @Size(max = 512, message = "交付信息不能超过 512 个字符")
    private String deliveryInfo;

    private LocalDateTime deliveryTime;
}
