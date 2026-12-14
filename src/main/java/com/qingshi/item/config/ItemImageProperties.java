package com.qingshi.item.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "item.image")
public class ItemImageProperties {

    private String storageDir = "uploads/items";
    private String publicBaseUrl = "/uploads/items";
    private long maxSizeBytes = 5L * 1024 * 1024;
}
