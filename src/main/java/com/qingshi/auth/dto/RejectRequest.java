package com.qingshi.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RejectRequest {

    @NotBlank(message = "驳回原因不能为空")
    @Size(max = 512, message = "驳回原因不能超过 512 个字符")
    private String reason;
}
