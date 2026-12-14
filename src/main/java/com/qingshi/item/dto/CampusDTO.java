package com.qingshi.item.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CampusDTO {

    private Long id;
    private String name;
    private String status;
    private Integer sortOrder;
    private LocalDateTime createdAt;
}
