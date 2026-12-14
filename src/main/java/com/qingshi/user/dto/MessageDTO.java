package com.qingshi.user.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class MessageDTO {

    private Long id;
    private Long conversationId;
    private Long senderId;
    private Long receiverId;
    private String content;
    private String msgType;
    private Boolean isRead;
    private LocalDateTime createTime;
    private Boolean contactMasked;
    private String safetyTip;
    private Boolean reportable;
}
