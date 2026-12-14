package com.qingshi.order.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderTimeoutScheduler {

    private final TradeOrderService tradeOrderService;

    @Scheduled(cron = "0 0 * * * *", zone = "Asia/Shanghai")
    public void processTimedOrders() {
        try {
            int count = tradeOrderService.cancelExpiredOrders();
            if (count > 0) {
                log.info("Cancelled {} expired pending trade orders", count);
            }
        } catch (Exception exception) {
            log.error("Failed to cancel expired trade orders", exception);
        }
        try {
            int count = tradeOrderService.autoConfirmReceiptOrders();
            if (count > 0) {
                log.info("Auto-confirmed receipt for {} trade orders", count);
            }
        } catch (Exception exception) {
            log.error("Failed to auto-confirm trade orders", exception);
        }
    }
}
