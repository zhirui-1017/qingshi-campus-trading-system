package com.qingshi.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AdminCampusRequest {

    @NotBlank(message = "校区名称不能为空")
    @Size(max = 64, message = "校区名称不能超过 64 个字符")
    private String name;

    private Integer sortOrder;

    @Size(max = 20, message = "校区状态不能超过 20 个字符")
    private String status;
}
