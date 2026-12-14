package com.qingshi.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AfterSaleRequest {

    @NotBlank(message = "售后原因不能为空")
    @Size(max = 512, message = "售后原因不能超过 512 个字符")
    private String reason;
}
