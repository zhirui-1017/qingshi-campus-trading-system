package com.qingshi.user.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ConversationDTO {

    private Long id;
    private Long itemId;
    private Long buyerId;
    private Long sellerId;
    private String lastMessage;
    private LocalDateTime lastMessageTime;
    private LocalDateTime createTime;
    private Long unreadCount;
    private ConversationItemDTO item;
    private ConversationPeerDTO peer;
}
