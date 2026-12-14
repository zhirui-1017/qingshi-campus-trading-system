package com.qingshi.order.dto;

import com.qingshi.item.entity.ItemStatus;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class OrderItemDTO {

    private Long id;
    private Long sellerId;
    private Long campusId;
    private String title;
    private BigDecimal price;
    private ItemStatus status;
    private String deliveryMethod;
    private String coverImage;
}
