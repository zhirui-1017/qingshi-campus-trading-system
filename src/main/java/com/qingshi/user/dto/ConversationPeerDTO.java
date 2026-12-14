package com.qingshi.user.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ConversationPeerDTO {

    private Long id;
    private String nickname;
    private String avatarUrl;
    private Integer creditScore;
    private String authStatus;
    private Boolean certified;
    private String creditLevel;
    private String creditLevelLabel;
    private BigDecimal averageRating;
    private Long reviewCount;
}
