package com.qingshi.admin.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AdminDTO {

    private Long id;

    @NotNull
    private Long userId;

    private LocalDateTime createdAt;
}
