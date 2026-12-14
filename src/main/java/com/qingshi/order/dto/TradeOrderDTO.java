package com.qingshi.order.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class TradeOrderDTO {

    private Long id;
    private String orderNo;
    private Long itemId;
    private Long buyerId;
    private Long sellerId;
    private Long campusId;
    private BigDecimal amount;
    private String deliveryMethod;
    private String deliveryInfo;
    private String buyerDeliveryInfo;
    private LocalDateTime buyerDeliveryTime;
    private String status;
    private String cancelReason;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime confirmTime;
    private LocalDateTime deliverTime;
    private LocalDateTime completeTime;
}
