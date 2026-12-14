package com.qingshi.order.event;

import java.time.LocalDateTime;

public record OrderCompletedEvent(
        Long orderId,
        Long buyerId,
        Long sellerId,
        boolean autoConfirmed,
        LocalDateTime completeTime
) {
}
