package com.qingshi.auth.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AuthApplyDTO {

    private Long id;
    private Long userId;
    private String studentNo;
    private String campusEmail;
    private String realName;
    private String evidenceUrl;
    private String status;
    private String rejectReason;
    private LocalDateTime submittedAt;
    private LocalDateTime reviewedAt;
}
