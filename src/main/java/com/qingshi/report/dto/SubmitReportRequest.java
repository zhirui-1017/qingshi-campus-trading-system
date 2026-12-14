package com.qingshi.report.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class SubmitReportRequest {

    @NotBlank(message = "举报对象类型不能为空")
    @Size(max = 20, message = "举报对象类型不能超过 20 个字符")
    private String targetType;

    @NotNull(message = "举报对象 ID 不能为空")
    @Positive(message = "举报对象 ID 必须大于 0")
    private Long targetId;

    @NotBlank(message = "举报原因不能为空")
    @Size(max = 128, message = "举报原因不能超过 128 个字符")
    private String reason;

    @NotBlank(message = "举报说明不能为空")
    @Size(max = 1000, message = "举报说明不能超过 1000 个字符")
    private String description;

    @Valid
    @Size(max = 3, message = "证据图片最多上传 3 张")
    private List<@NotBlank(message = "证据图片地址不能为空")
            @Size(max = 512, message = "证据图片地址不能超过 512 个字符") String> evidenceUrls;
}
