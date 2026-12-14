package com.qingshi.item.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SearchHistoryRequest {

    @NotBlank(message = "关键词不能为空")
    @Size(max = 128, message = "关键词不能超过 128 个字符")
    private String keyword;
}
