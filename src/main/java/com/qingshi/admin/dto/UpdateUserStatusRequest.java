package com.qingshi.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateUserStatusRequest {

    @NotBlank(message = "用户状态不能为空")
    @Size(max = 20, message = "用户状态不能超过 20 个字符")
    private String status;

    @Size(max = 512, message = "状态变更原因不能超过 512 个字符")
    private String reason;
}
