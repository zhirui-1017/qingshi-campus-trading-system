package com.qingshi.item.dto;

import com.qingshi.item.entity.ItemStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ItemDTO {

    private Long id;

    @NotNull
    private Long sellerId;

    @NotNull
    private Long categoryId;

    private Long campusId;

    @NotBlank
    @Size(max = 128)
    private String title;

    @NotBlank
    private String description;

    @Size(max = 32)
    private String itemCondition;

    @NotNull
    @DecimalMin("0.01")
    private BigDecimal price;

    @DecimalMin("0.00")
    private BigDecimal originalPrice;

    private String imageUrls;

    @Size(max = 32)
    private String deliveryMethod;

    private ItemStatus status;
    private String auditStatus;
    private Integer viewCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
