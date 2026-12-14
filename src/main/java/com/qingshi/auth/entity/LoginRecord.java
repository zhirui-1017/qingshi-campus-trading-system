package com.qingshi.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("login_record")
public class LoginRecord {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String loginType;
    private Boolean success;
    private Boolean riskFlag;
    private String ipAddress;
    private String userAgent;
    private String failureReason;
    private LocalDateTime loginAt;
}
