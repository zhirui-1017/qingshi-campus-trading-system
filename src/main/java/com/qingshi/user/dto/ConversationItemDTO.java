package com.qingshi.user.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ConversationItemDTO {

    private Long id;
    private String title;
    private BigDecimal price;
    private String imageUrl;
    private String status;
}
