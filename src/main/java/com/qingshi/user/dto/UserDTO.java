package com.qingshi.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserDTO {

    private Long id;

    @NotBlank
    @Size(max = 32)
    private String studentNo;

    @NotBlank
    @Size(max = 64)
    private String nickname;

    @Size(max = 512)
    private String avatarUrl;

    @NotBlank
    @Size(max = 20)
    private String phone;

    @NotBlank
    @Size(max = 100)
    private String password;

    @Size(max = 128)
    private String department;

    private Long campusId;
    private String certificationStatus;
    private Integer creditScore;
    private String role;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
