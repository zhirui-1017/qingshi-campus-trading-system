package com.qingshi.item.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class CreateItemRequest {

    @NotBlank(message = "标题不能为空")
    @Size(max = 128, message = "标题不能超过 128 个字符")
    private String title;

    @NotBlank(message = "描述不能为空")
    @Size(max = 5000, message = "描述不能超过 5000 个字符")
    private String description;

    @NotNull(message = "价格不能为空")
    @DecimalMin(value = "0.01", message = "价格必须大于 0")
    @Digits(integer = 8, fraction = 2, message = "价格最多保留两位小数")
    private BigDecimal price;

    @DecimalMin(value = "0.00", message = "原价不能小于 0")
    @Digits(integer = 8, fraction = 2, message = "原价最多保留两位小数")
    private BigDecimal originalPrice;

    @NotBlank(message = "成色不能为空")
    @Size(max = 32, message = "成色不能超过 32 个字符")
    private String condition;

    @NotNull(message = "分类不能为空")
    @Positive(message = "分类 ID 必须大于 0")
    private Long categoryId;

    @NotNull(message = "校区不能为空")
    @Positive(message = "校区 ID 必须大于 0")
    private Long campusId;

    @NotBlank(message = "交付方式不能为空")
    @Size(max = 32, message = "交付方式不能超过 32 个字符")
    private String deliveryMethod;

    @JsonAlias("imageUrls")
    @JsonFormat(with = JsonFormat.Feature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
    @NotEmpty(message = "至少上传 1 张商品图片")
    @Size(max = 9, message = "商品图片不能超过 9 张")
    private List<
            @NotBlank(message = "图片地址不能为空")
            @Pattern(
                    regexp = "^(https?://.+|/uploads/items/[A-Za-z0-9._-]+)$",
                    message = "图片地址必须为 HTTP/HTTPS URL 或系统上传地址"
            )
            @Size(max = 512, message = "图片地址不能超过 512 个字符")
            String> images;
}
