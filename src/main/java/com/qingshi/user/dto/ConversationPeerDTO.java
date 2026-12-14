package com.qingshi.user.dto;

import lombok.Data;

@Data
public class ConversationPeerDTO {

    private Long id;
    private String nickname;
    private String avatarUrl;
    private Integer creditScore;
    private String authStatus;
    private Boolean certified;
}
