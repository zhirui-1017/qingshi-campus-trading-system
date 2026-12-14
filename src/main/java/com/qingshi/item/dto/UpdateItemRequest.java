package com.qingshi.item.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class UpdateItemRequest {

    @Size(min = 1, max = 128, message = "标题长度必须在 1 到 128 个字符之间")
    private String title;

    @Size(min = 1, max = 5000, message = "描述长度必须在 1 到 5000 个字符之间")
    private String description;

    @DecimalMin(value = "0.01", message = "价格必须大于 0")
    @Digits(integer = 8, fraction = 2, message = "价格最多保留两位小数")
    private BigDecimal price;

    @DecimalMin(value = "0.00", message = "原价不能小于 0")
    @Digits(integer = 8, fraction = 2, message = "原价最多保留两位小数")
    private BigDecimal originalPrice;

    @Size(min = 1, max = 32, message = "成色长度必须在 1 到 32 个字符之间")
    private String condition;

    @Positive(message = "分类 ID 必须大于 0")
    private Long categoryId;

    @Positive(message = "校区 ID 必须大于 0")
    private Long campusId;

    @Size(min = 1, max = 32, message = "交付方式长度必须在 1 到 32 个字符之间")
    private String deliveryMethod;

    @JsonAlias("imageUrls")
    @JsonFormat(with = JsonFormat.Feature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
    @Size(min = 1, max = 9, message = "商品图片数量必须在 1 到 9 张之间")
    private List<
            @NotBlank(message = "图片地址不能为空")
            @Pattern(
                    regexp = "^(https?://.+|/uploads/items/[A-Za-z0-9._-]+)$",
                    message = "图片地址必须为 HTTP/HTTPS URL 或系统上传地址"
            )
            @Size(max = 512, message = "图片地址不能超过 512 个字符")
            String> images;
}
