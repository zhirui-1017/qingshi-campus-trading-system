package com.qingshi.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ContactUpdateRequest {

    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    @Pattern(regexp = "^\\d{6}$", message = "短信验证码必须为 6 位数字")
    private String smsCode;

    @Size(max = 255, message = "交付地点不能超过 255 个字符")
    private String deliveryLocation;
}
