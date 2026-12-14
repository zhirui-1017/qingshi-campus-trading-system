package com.qingshi.item.service;

import com.qingshi.item.config.ItemAuditProperties;
import com.qingshi.item.entity.Item;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ItemAuditPolicy {

    private final ItemAuditProperties properties;

    public boolean shouldAutoApprove(Item item) {
        if (!properties.isAutoApproveEnabled() || item.getPrice() == null) {
            return false;
        }
        if (properties.getAutoApproveMaxPrice() == null) {
            return true;
        }
        return item.getPrice().compareTo(properties.getAutoApproveMaxPrice()) <= 0;
    }
}
