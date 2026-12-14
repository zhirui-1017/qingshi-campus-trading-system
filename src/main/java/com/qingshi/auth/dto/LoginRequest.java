package com.qingshi.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class LoginRequest {

    @NotBlank(message = "微信登录 code 不能为空")
    @Size(max = 128, message = "微信登录 code 过长")
    private String code;
}
