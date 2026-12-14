package com.qingshi.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ResolveOrderRequest {

    @NotBlank(message = "纠纷处理结果不能为空")
    @Size(max = 20, message = "纠纷处理结果不能超过 20 个字符")
    private String result;

    @NotBlank(message = "处理说明不能为空")
    @Size(max = 1000, message = "处理说明不能超过 1000 个字符")
    private String remark;
}
