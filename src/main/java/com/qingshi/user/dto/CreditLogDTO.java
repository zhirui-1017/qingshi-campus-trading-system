package com.qingshi.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CreditLogDTO {

    private Long id;

    @NotNull
    private Long userId;

    @NotNull
    private Integer delta;

    @NotBlank
    @Size(max = 255)
    private String reason;

    private Long refId;

    private LocalDateTime createTime;
}
