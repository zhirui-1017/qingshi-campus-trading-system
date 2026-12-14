package com.qingshi.item.service;

import com.qingshi.item.config.ItemAuditProperties;
import com.qingshi.item.config.ItemImageProperties;
import com.qingshi.item.domain.DeliveryMethod;
import com.qingshi.item.dto.DeliveryMethodDTO;
import com.qingshi.item.dto.ItemPublishConfigDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ItemPublishConfigService {

    private static final List<String> CONDITIONS = List.of(
            "全新",
            "九成新",
            "八成新",
            "七成新",
            "六成新及以下"
    );

    private final CategoryService categoryService;
    private final CampusService campusService;
    private final ItemImageProperties imageProperties;
    private final ItemAuditProperties auditProperties;

    public ItemPublishConfigDTO getConfig() {
        ItemPublishConfigDTO config = new ItemPublishConfigDTO();
        config.setCategories(categoryService.listEnabled());
        config.setCampuses(campusService.listEnabled());
        config.setDeliveryMethods(Arrays.stream(DeliveryMethod.values())
                .map(method -> new DeliveryMethodDTO(method.getCode(), method.getLabel()))
                .toList());
        config.setConditions(CONDITIONS);
        config.setMinImages(1);
        config.setMaxImages(9);
        config.setMaxImageSizeBytes(imageProperties.getMaxSizeBytes());
        config.setAutoApproveEnabled(auditProperties.isAutoApproveEnabled());
        return config;
    }
}
