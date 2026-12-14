package com.qingshi.order.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
public class TradeOrderDetailDTO extends TradeOrderDTO {

    private OrderItemDTO item;
    private List<OrderTimelineDTO> timeline;
}
