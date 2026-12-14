package com.qingshi.item.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("item")
public class Item {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long sellerId;
    private Long categoryId;
    private Long campusId;
    private String title;
    private String description;
    private String itemCondition;
    private BigDecimal price;
    private BigDecimal originalPrice;
    private String imageUrls;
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
