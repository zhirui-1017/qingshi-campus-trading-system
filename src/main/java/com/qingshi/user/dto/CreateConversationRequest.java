package com.qingshi.user.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateConversationRequest {

    @NotNull(message = "商品 ID 不能为空")
    private Long itemId;
}
