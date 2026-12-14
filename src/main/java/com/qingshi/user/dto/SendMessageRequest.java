package com.qingshi.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SendMessageRequest {

    @NotNull(message = "会话 ID 不能为空")
    private Long conversationId;

    @NotBlank(message = "消息内容不能为空")
    @Size(max = 2048, message = "消息内容不能超过 2048 个字符")
    private String content;

    @Size(max = 20, message = "消息类型长度不能超过 20 个字符")
    private String msgType;
}
