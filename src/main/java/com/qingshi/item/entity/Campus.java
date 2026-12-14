package com.qingshi.item.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("campus")
public class Campus {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String status;
    private Integer sortOrder;
    private LocalDateTime createdAt;
}
