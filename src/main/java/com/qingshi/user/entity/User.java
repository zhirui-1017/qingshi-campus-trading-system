package com.qingshi.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("user")
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String openid;
    private String studentNo;
    private String realName;
    private String campusEmail;
    private String nickname;
    private String avatarUrl;
    private String phone;
    private String password;
    private String grade;
    private String department;
    private Long campusId;
    private String deliveryLocation;
    private String bio;
    @TableField("certification_status")
    private String authStatus;
    private Integer creditScore;
    private Boolean messageReminderEnabled;
    private String role;
    private String status;
    private String statusReason;
    private Long statusUpdatedBy;
    private LocalDateTime statusUpdatedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
