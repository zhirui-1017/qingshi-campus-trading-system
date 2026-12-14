package com.qingshi.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class VerificationApplyRequest {

    @Size(max = 32, message = "学号不能超过 32 个字符")
    private String studentNo;

    @Email(message = "校内邮箱格式不正确")
    @Size(max = 128, message = "校内邮箱不能超过 128 个字符")
    private String campusEmail;

    @NotBlank(message = "真实姓名不能为空")
    @Size(max = 64, message = "真实姓名不能超过 64 个字符")
    private String realName;

    @Pattern(regexp = "^https?://.+$", message = "认证材料地址必须为 HTTP 或 HTTPS URL")
    @Size(max = 512, message = "认证材料地址不能超过 512 个字符")
    private String evidenceUrl;
}
