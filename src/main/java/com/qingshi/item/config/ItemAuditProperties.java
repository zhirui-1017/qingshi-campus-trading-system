package com.qingshi.item.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
@Component
@ConfigurationProperties(prefix = "item.audit")
public class ItemAuditProperties {

    private boolean autoApproveEnabled;
    private BigDecimal autoApproveMaxPrice = new BigDecimal("5000.00");
    private List<String> sensitiveWords = new ArrayList<>(List.of(
            "代考",
            "办证",
            "违禁品",
            "枪支",
            "毒品",
            "赌博",
            "色情",
            "诈骗"
    ));
}
