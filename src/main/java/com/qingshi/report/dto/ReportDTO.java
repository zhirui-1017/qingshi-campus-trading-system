package com.qingshi.report.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class ReportDTO {

    private Long id;
    private Long reporterId;
    private String targetType;
    private Long targetId;
    private Long campusId;
    private String reason;
    private String description;
    private List<String> evidenceUrls;
    private String status;
    private String handleAction;
    private Long handlerId;
    private String handleResult;
    private LocalDateTime handledAt;
    private LocalDateTime createdAt;
}
