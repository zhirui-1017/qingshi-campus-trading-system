package com.qingshi.report.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ReportDTO {

    private Long id;

    @NotNull
    private Long reporterId;

    @NotBlank
    @Size(max = 20)
    private String targetType;

    @NotNull
    private Long targetId;

    @NotBlank
    @Size(max = 128)
    private String reason;

    @Size(max = 1000)
    private String description;

    private String evidenceUrls;
    private String status;
    private Long handlerId;

    @Size(max = 1000)
    private String handleResult;

    private LocalDateTime handledAt;
    private LocalDateTime createdAt;
}
