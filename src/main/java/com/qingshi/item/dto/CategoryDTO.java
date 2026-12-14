package com.qingshi.item.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CategoryDTO {

    private Long id;

    @NotNull
    private Long parentId;

    @NotBlank
    @Size(max = 64)
    private String name;

    @Size(max = 512)
    private String iconUrl;

    @NotNull
    private Integer sortOrder;

    @NotBlank
    @Size(max = 20)
    private String status;

    private LocalDateTime createdAt;
}
