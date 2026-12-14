package com.qingshi.report.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class HandleReportRequest {

    @NotBlank(message = "处理动作不能为空")
    @Size(max = 20, message = "处理动作不能超过 20 个字符")
    private String action;

    @NotBlank(message = "处理结果不能为空")
    @Size(max = 1000, message = "处理结果不能超过 1000 个字符")
    private String reason;
}
