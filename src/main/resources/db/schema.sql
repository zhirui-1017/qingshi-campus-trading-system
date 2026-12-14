CREATE DATABASE IF NOT EXISTS `qingshi`
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE `qingshi`;

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `user` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `openid` VARCHAR(128) DEFAULT NULL COMMENT '微信 openid',
    `student_no` VARCHAR(32) DEFAULT NULL,
    `real_name` VARCHAR(64) DEFAULT NULL,
    `campus_email` VARCHAR(128) DEFAULT NULL,
    `nickname` VARCHAR(64) NOT NULL DEFAULT '微信用户',
    `avatar_url` VARCHAR(512) DEFAULT NULL,
    `phone` VARCHAR(20) DEFAULT NULL COMMENT '完整手机号仅存库，不直接返回前端',
    `password` VARCHAR(100) DEFAULT NULL COMMENT 'BCrypt hash',
    `grade` VARCHAR(32) DEFAULT NULL,
    `department` VARCHAR(128) DEFAULT NULL,
    `campus_id` BIGINT UNSIGNED DEFAULT NULL,
    `delivery_location` VARCHAR(255) DEFAULT NULL COMMENT '默认校内交付地点',
    `bio` VARCHAR(500) DEFAULT NULL,
    `certification_status` VARCHAR(20) NOT NULL DEFAULT 'UNVERIFIED',
    `credit_score` INT NOT NULL DEFAULT 100,
    `message_reminder_enabled` TINYINT(1) NOT NULL DEFAULT 1,
    `role` VARCHAR(20) NOT NULL DEFAULT 'USER',
    `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    `status_reason` VARCHAR(512) DEFAULT NULL COMMENT '封禁或解封原因',
    `status_updated_by` BIGINT UNSIGNED DEFAULT NULL COMMENT '最近一次状态调整管理员 ID',
    `status_updated_at` DATETIME DEFAULT NULL COMMENT '最近一次状态调整时间',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_openid` (`openid`),
    UNIQUE KEY `uk_user_student_no` (`student_no`),
    UNIQUE KEY `uk_user_campus_email` (`campus_email`),
    UNIQUE KEY `uk_user_phone` (`phone`),
    KEY `idx_user_campus_status` (`campus_id`, `status`),
    CONSTRAINT `chk_user_credit_score` CHECK (`credit_score` BETWEEN 0 AND 200)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `auth_apply` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT UNSIGNED NOT NULL,
    `student_no` VARCHAR(32) DEFAULT NULL,
    `campus_email` VARCHAR(128) DEFAULT NULL,
    `real_name` VARCHAR(64) NOT NULL,
    `evidence_url` VARCHAR(512) DEFAULT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    `reject_reason` VARCHAR(512) DEFAULT NULL,
    `reviewer_id` BIGINT UNSIGNED DEFAULT NULL,
    `submitted_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `reviewed_at` DATETIME DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `pending_key` TINYINT GENERATED ALWAYS AS (
        CASE WHEN `status` = 'PENDING' THEN 1 ELSE NULL END
    ) STORED,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_auth_apply_user_pending` (`user_id`, `pending_key`),
    KEY `idx_auth_apply_status_submitted` (`status`, `submitted_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `login_record` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT UNSIGNED NOT NULL,
    `login_type` VARCHAR(20) NOT NULL,
    `success` TINYINT(1) NOT NULL,
    `risk_flag` TINYINT(1) NOT NULL DEFAULT 0,
    `ip_address` VARCHAR(64) DEFAULT NULL,
    `user_agent` VARCHAR(512) DEFAULT NULL,
    `failure_reason` VARCHAR(255) DEFAULT NULL,
    `login_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_login_record_user_time` (`user_id`, `login_at`),
    KEY `idx_login_record_user_success_ip` (`user_id`, `success`, `ip_address`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `auth_audit_log` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `operator_id` BIGINT UNSIGNED NOT NULL,
    `action` VARCHAR(32) NOT NULL,
    `target_type` VARCHAR(32) NOT NULL,
    `target_id` BIGINT UNSIGNED NOT NULL,
    `detail` VARCHAR(1000) DEFAULT NULL,
    `ip_address` VARCHAR(64) DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_auth_audit_operator_time` (`operator_id`, `created_at`),
    KEY `idx_auth_audit_target` (`target_type`, `target_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `category` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `parent_id` BIGINT UNSIGNED NOT NULL DEFAULT 0,
    `name` VARCHAR(64) NOT NULL,
    `icon_url` VARCHAR(512) DEFAULT NULL,
    `sort_order` INT NOT NULL DEFAULT 0,
    `status` VARCHAR(20) NOT NULL DEFAULT 'ENABLED',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_category_parent_name` (`parent_id`, `name`),
    KEY `idx_category_status_sort` (`status`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `campus` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `name` VARCHAR(64) NOT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'ENABLED',
    `sort_order` INT NOT NULL DEFAULT 0,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_campus_name` (`name`),
    KEY `idx_campus_status_sort` (`status`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT IGNORE INTO `campus` (`name`, `status`, `sort_order`)
VALUES ('主校区', 'ENABLED', 1);

INSERT IGNORE INTO `category` (`parent_id`, `name`, `sort_order`, `status`)
VALUES (0, '教材书籍', 1, 'ENABLED'),
       (0, '数码电子', 2, 'ENABLED'),
       (0, '生活用品', 3, 'ENABLED'),
       (0, '文体器材', 4, 'ENABLED');

CREATE TABLE IF NOT EXISTS `item` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `seller_id` BIGINT UNSIGNED NOT NULL,
    `category_id` BIGINT UNSIGNED NOT NULL,
    `campus_id` BIGINT UNSIGNED DEFAULT NULL,
    `title` VARCHAR(128) NOT NULL,
    `description` TEXT NOT NULL,
    `item_condition` VARCHAR(32) DEFAULT NULL,
    `price` DECIMAL(10, 2) NOT NULL,
    `original_price` DECIMAL(10, 2) DEFAULT NULL,
    `image_urls` TEXT DEFAULT NULL,
    `delivery_method` VARCHAR(32) DEFAULT NULL,
    `status` ENUM('DRAFT', 'PENDING', 'ON_SALE', 'RESERVED', 'SOLD', 'OFF_SHELF', 'VIOLATION', 'REJECTED')
        NOT NULL DEFAULT 'PENDING',
    `audit_status` VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    `reject_reason` VARCHAR(512) DEFAULT NULL COMMENT '审核意见，等价 audit_reason',
    `reviewer_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '审核人/下架操作人，等价 audit_by',
    `reviewed_at` DATETIME DEFAULT NULL COMMENT '审核或下架时间，等价 audit_time',
    `view_count` INT UNSIGNED NOT NULL DEFAULT 0,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_item_seller_status` (`seller_id`, `status`),
    KEY `idx_item_category_status` (`category_id`, `status`),
    KEY `idx_item_status` (`status`),
    KEY `idx_item_campus_id` (`campus_id`),
    KEY `idx_item_status_view_count` (`status`, `view_count`),
    CONSTRAINT `chk_item_price` CHECK (`price` > 0),
    CONSTRAINT `chk_item_original_price` CHECK (`original_price` IS NULL OR `original_price` >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `trade_order` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `order_no` VARCHAR(64) NOT NULL,
    `item_id` BIGINT UNSIGNED NOT NULL,
    `buyer_id` BIGINT UNSIGNED NOT NULL,
    `seller_id` BIGINT UNSIGNED NOT NULL,
    `campus_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '订单所属校区',
    `amount` DECIMAL(10, 2) NOT NULL,
    `delivery_method` VARCHAR(32) NOT NULL,
    `delivery_info` VARCHAR(512) DEFAULT NULL COMMENT '交付地点或快递信息',
    `buyer_delivery_info` VARCHAR(512) DEFAULT NULL COMMENT '买方登记的交付信息',
    `buyer_delivery_time` DATETIME DEFAULT NULL,
    `status` ENUM('PENDING_SELLER', 'TO_DELIVER', 'DELIVERING', 'COMPLETED', 'CANCELLED', 'AFTER_SALE')
        NOT NULL DEFAULT 'PENDING_SELLER',
    `active_key` TINYINT GENERATED ALWAYS AS (
        CASE
            WHEN `status` IN ('PENDING_SELLER', 'TO_DELIVER', 'DELIVERING', 'AFTER_SALE') THEN 1
            ELSE NULL
        END
    ) STORED,
    `cancel_reason` VARCHAR(512) DEFAULT NULL COMMENT '取消、拒绝、超时或售后原因',
    `remark` VARCHAR(512) DEFAULT NULL,
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `confirm_time` DATETIME DEFAULT NULL,
    `deliver_time` DATETIME DEFAULT NULL,
    `complete_time` DATETIME DEFAULT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_trade_order_no` (`order_no`),
    UNIQUE KEY `uk_trade_order_active_item` (`item_id`, `active_key`),
    KEY `idx_trade_order_item_buyer_status` (`item_id`, `buyer_id`, `status`),
    KEY `idx_trade_order_buyer_status_time` (`buyer_id`, `status`, `create_time`),
    KEY `idx_trade_order_seller_status_time` (`seller_id`, `status`, `create_time`),
    KEY `idx_trade_order_campus_time` (`campus_id`, `create_time`),
    KEY `idx_trade_order_pending_time` (`status`, `create_time`),
    CONSTRAINT `chk_trade_order_amount` CHECK (`amount` > 0),
    CONSTRAINT `chk_trade_order_parties` CHECK (`buyer_id` <> `seller_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `trade_order_trace` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `order_id` BIGINT UNSIGNED NOT NULL,
    `operator_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '系统自动操作时为空',
    `operator_role` VARCHAR(20) NOT NULL COMMENT 'BUYER, SELLER, ADMIN, SYSTEM',
    `action` VARCHAR(32) NOT NULL,
    `from_status` VARCHAR(32) DEFAULT NULL,
    `to_status` VARCHAR(32) DEFAULT NULL,
    `description` VARCHAR(1000) DEFAULT NULL,
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_trade_order_trace_order_time` (`order_id`, `create_time`),
    KEY `idx_trade_order_trace_operator_time` (`operator_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `conversation` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `item_id` BIGINT UNSIGNED NOT NULL,
    `buyer_id` BIGINT UNSIGNED NOT NULL,
    `seller_id` BIGINT UNSIGNED NOT NULL,
    `last_message` TEXT DEFAULT NULL,
    `last_message_time` DATETIME DEFAULT NULL,
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_conversation_item_parties` (`item_id`, `buyer_id`, `seller_id`),
    KEY `idx_conversation_buyer_time` (`buyer_id`, `last_message_time`),
    KEY `idx_conversation_seller_time` (`seller_id`, `last_message_time`),
    CONSTRAINT `chk_conversation_parties` CHECK (`buyer_id` <> `seller_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `review` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `order_id` BIGINT UNSIGNED NOT NULL,
    `reviewer_id` BIGINT UNSIGNED NOT NULL,
    `reviewee_id` BIGINT UNSIGNED NOT NULL,
    `rating` TINYINT UNSIGNED NOT NULL,
    `tags` VARCHAR(512) DEFAULT NULL,
    `content` VARCHAR(1000) DEFAULT NULL,
    `display_status` VARCHAR(20) NOT NULL DEFAULT 'VISIBLE',
    `appeal_content` VARCHAR(1000) DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_review_order_reviewer` (`order_id`, `reviewer_id`),
    KEY `idx_review_reviewee_created` (`reviewee_id`, `created_at`),
    CONSTRAINT `chk_review_rating` CHECK (`rating` BETWEEN 1 AND 5),
    CONSTRAINT `chk_review_parties` CHECK (`reviewer_id` <> `reviewee_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `report` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `reporter_id` BIGINT UNSIGNED NOT NULL,
    `target_type` VARCHAR(20) NOT NULL,
    `target_id` BIGINT UNSIGNED NOT NULL,
    `campus_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '举报所属校区',
    `reason` VARCHAR(128) NOT NULL,
    `description` VARCHAR(1000) DEFAULT NULL,
    `evidence_urls` TEXT DEFAULT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    `handle_action` VARCHAR(20) DEFAULT NULL COMMENT 'IGNORE/WARN/TAKEDOWN/LIMIT/BAN',
    `handler_id` BIGINT UNSIGNED DEFAULT NULL,
    `handle_result` VARCHAR(1000) DEFAULT NULL,
    `handled_at` DATETIME DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_report_target` (`target_type`, `target_id`),
    KEY `idx_report_status_created` (`status`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `message` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `conversation_id` BIGINT UNSIGNED NOT NULL,
    `sender_id` BIGINT UNSIGNED NOT NULL,
    `receiver_id` BIGINT UNSIGNED NOT NULL,
    `content` TEXT NOT NULL,
    `msg_type` VARCHAR(20) NOT NULL DEFAULT 'TEXT',
    `is_read` TINYINT(1) NOT NULL DEFAULT 0,
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_message_conversation_time` (`conversation_id`, `create_time`),
    KEY `idx_message_conversation_id` (`conversation_id`, `id`),
    KEY `idx_message_receiver_read` (`receiver_id`, `is_read`),
    CONSTRAINT `chk_message_type` CHECK (`msg_type` IN ('TEXT', 'IMAGE')),
    CONSTRAINT `chk_message_parties` CHECK (`sender_id` <> `receiver_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `credit_log` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT UNSIGNED NOT NULL,
    `delta` INT NOT NULL,
    `reason` VARCHAR(255) NOT NULL,
    `ref_id` BIGINT UNSIGNED DEFAULT NULL,
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_credit_log_user_time` (`user_id`, `create_time`),
    KEY `idx_credit_log_user_reason_ref` (`user_id`, `reason`, `ref_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `admin` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT UNSIGNED NOT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_admin_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `admin_operation_log` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `operator_id` BIGINT UNSIGNED NOT NULL COMMENT '管理员用户 ID',
    `action` VARCHAR(64) NOT NULL COMMENT '管理员操作动作',
    `target_type` VARCHAR(32) NOT NULL COMMENT '操作对象类型',
    `target_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '操作对象 ID',
    `detail` VARCHAR(1000) DEFAULT NULL COMMENT '操作详情',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_admin_op_operator_time` (`operator_id`, `created_at`),
    KEY `idx_admin_op_target` (`target_type`, `target_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
