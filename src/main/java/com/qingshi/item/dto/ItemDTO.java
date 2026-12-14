package com.qingshi.item.dto;

import com.qingshi.item.entity.ItemStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class ItemDTO {

    private Long id;
    private Long sellerId;
    private Long categoryId;
    private Long campusId;
    private String title;
    private String description;
    private String condition;
    private BigDecimal price;
    private BigDecimal originalPrice;
    private List<String> images;
    private String deliveryMethod;
    private ItemStatus status;
    private String auditStatus;
    private String rejectReason;
    private Long reviewerId;
    private LocalDateTime reviewedAt;
    private Integer viewCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
