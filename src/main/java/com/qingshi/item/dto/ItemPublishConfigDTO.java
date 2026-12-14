package com.qingshi.item.dto;

import lombok.Data;

import java.util.List;

@Data
public class ItemPublishConfigDTO {

    private List<CategoryDTO> categories;
    private List<CampusDTO> campuses;
    private List<DeliveryMethodDTO> deliveryMethods;
    private List<String> conditions;
    private int minImages;
    private int maxImages;
    private long maxImageSizeBytes;
    private boolean autoApproveEnabled;
}
