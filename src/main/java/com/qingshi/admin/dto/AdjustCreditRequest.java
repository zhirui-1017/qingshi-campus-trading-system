package com.qingshi.admin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AdjustCreditRequest {

    @NotNull(message = "信用分变动值不能为空")
    @Min(value = -200, message = "单次信用分调整不能小于 -200")
    @Max(value = 200, message = "单次信用分调整不能大于 200")
    private Integer delta;

    @NotBlank(message = "调整原因不能为空")
    @Size(max = 255, message = "调整原因不能超过 255 个字符")
    private String reason;
}
