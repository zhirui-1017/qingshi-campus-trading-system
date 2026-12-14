package com.qingshi.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AdminCategoryRequest {

    private Long parentId;

    @NotBlank(message = "分类名称不能为空")
    @Size(max = 64, message = "分类名称不能超过 64 个字符")
    private String name;

    @Size(max = 512, message = "分类图标地址不能超过 512 个字符")
    private String iconUrl;

    private Integer sortOrder;

    @Size(max = 20, message = "分类状态不能超过 20 个字符")
    private String status;
}
