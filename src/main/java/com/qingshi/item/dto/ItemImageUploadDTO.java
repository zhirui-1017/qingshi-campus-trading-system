package com.qingshi.item.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ItemImageUploadDTO {

    private String url;
    private String fileName;
    private String contentType;
    private long size;
}
