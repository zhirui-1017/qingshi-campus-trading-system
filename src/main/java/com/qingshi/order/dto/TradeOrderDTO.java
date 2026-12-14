package com.qingshi.order.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class TradeOrderDTO {

    private Long id;

    @Size(max = 64)
    private String orderNo;

    @NotNull
    private Long itemId;

    @NotNull
    private Long buyerId;

    @NotNull
    private Long sellerId;

    @NotNull
    @DecimalMin("0.01")
    private BigDecimal amount;

    @Size(max = 32)
    private String tradeMethod;

    @Size(max = 512)
    private String deliveryInfo;

    private String status;

    @Size(max = 512)
    private String cancelReason;

    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
}
