package com.qingshi.admin.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class AdminOverviewDTO {

    private Long userCount;
    private Long verifiedUserCount;
    private Long itemCount;
    private Long onSaleItemCount;
    private Long orderCount;
    private Long completedOrderCount;
    private BigDecimal completedAmount;
    private Long pendingReportCount;
    private Long pendingItemCount;
}
