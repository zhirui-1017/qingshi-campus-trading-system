package com.qingshi.user.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserDTO {

    private Long id;

    private String studentNo;

    private String realName;

    private String campusEmail;

    private String nickname;

    private String avatarUrl;

    /**
     * Database stores the complete phone number. DTO conversion masks it.
     */
    private String phone;

    private String grade;

    private String department;

    private Long campusId;

    private String deliveryLocation;

    private String bio;

    private String authStatus;

    private Integer creditScore;

    private String role;

    private String status;

    private String statusReason;

    private Long statusUpdatedBy;

    private LocalDateTime statusUpdatedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
