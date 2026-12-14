package com.qingshi.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("trade_order")
public class TradeOrder {

    @TableId(type = IdType.AUTO)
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

    /**
     * Compatibility accessors for the already implemented review module.
     */
    public LocalDateTime getCompletedAt() {
        return completeTime;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completeTime = completedAt;
    }
}
