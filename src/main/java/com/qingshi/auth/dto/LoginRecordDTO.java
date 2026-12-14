package com.qingshi.auth.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class LoginRecordDTO {

    private Long id;
    private String loginType;
    private Boolean success;
    private Boolean riskFlag;
    private String ipAddress;
    private String userAgent;
    private String failureReason;
    private LocalDateTime loginAt;
}
