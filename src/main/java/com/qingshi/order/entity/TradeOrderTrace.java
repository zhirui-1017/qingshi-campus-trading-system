package com.qingshi.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("trade_order_trace")
public class TradeOrderTrace {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long operatorId;
    private String operatorRole;
    private String action;
    private String fromStatus;
    private String toStatus;
    private String description;
    private LocalDateTime createTime;
}
