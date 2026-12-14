package com.qingshi.user.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ProfileUpdateRequest {

    @Size(min = 1, max = 64, message = "昵称长度必须在 1 到 64 个字符之间")
    private String nickname;

    @Pattern(regexp = "^https?://.+$", message = "头像地址必须为 HTTP 或 HTTPS URL")
    @Size(max = 512, message = "头像地址不能超过 512 个字符")
    private String avatarUrl;

    @Size(max = 32, message = "年级不能超过 32 个字符")
    private String grade;

    @Size(max = 128, message = "院系不能超过 128 个字符")
    private String department;

    private Long campusId;

    @Size(max = 500, message = "简介不能超过 500 个字符")
    private String bio;
}
