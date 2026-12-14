package com.qingshi.order.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RejectOrderRequest {

    @Size(max = 512, message = "拒绝原因不能超过 512 个字符")
    private String reason;
}
