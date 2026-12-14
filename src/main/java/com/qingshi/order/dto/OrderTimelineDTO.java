package com.qingshi.order.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderTimelineDTO {

    private String status;
    private LocalDateTime time;
    private String action;
    private Long operatorId;
    private String operatorRole;
    private String description;
}
