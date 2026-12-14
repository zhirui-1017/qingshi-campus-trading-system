package com.qingshi.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class MessageDTO {

    private Long id;

    @NotBlank
    @Size(max = 64)
    private String conversationId;

    @NotNull
    private Long senderId;

    @NotNull
    private Long receiverId;

    @NotBlank
    private String content;

    @Size(max = 20)
    private String messageType;

    private Boolean readStatus;
    private LocalDateTime createdAt;
}
