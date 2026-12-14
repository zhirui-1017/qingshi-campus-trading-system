package com.qingshi.order.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "order")
public class OrderProperties {

    private int lockTtlMinutes = 5;
    private int confirmTimeoutHours = 24;
    private int autoConfirmReceiptDays = 7;
    private int scanBatchSize = 200;
}
