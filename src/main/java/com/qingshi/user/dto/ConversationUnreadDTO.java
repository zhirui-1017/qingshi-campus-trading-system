package com.qingshi.user.dto;

import lombok.Data;

@Data
public class ConversationUnreadDTO {

    private Long conversationId;
    private Long unreadCount;
}
