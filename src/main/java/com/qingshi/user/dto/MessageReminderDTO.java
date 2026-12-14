package com.qingshi.user.dto;

import lombok.Data;

import java.util.List;

@Data
public class MessageReminderDTO {

    private Long totalUnread;
    private Boolean reminderEnabled;
    private List<ConversationUnreadDTO> conversations;
}
