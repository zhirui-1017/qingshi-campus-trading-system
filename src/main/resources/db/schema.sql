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
    `reject_reason` VARCHAR(512) DEFAULT NULL,
    `reviewer_id` BIGINT UNSIGNED DEFAULT NULL,
    `reviewed_at` DATETIME DEFAULT NULL,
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
    `amount` DECIMAL(10, 2) NOT NULL,
    `trade_method` VARCHAR(32) DEFAULT NULL,
    `delivery_info` VARCHAR(512) DEFAULT NULL,
    `status` ENUM('PENDING_CONFIRMATION', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED', 'CLOSED')
        NOT NULL DEFAULT 'PENDING_CONFIRMATION',
    `in_progress_key` TINYINT GENERATED ALWAYS AS (
        CASE WHEN `status` = 'IN_PROGRESS' THEN 1 ELSE NULL END
    ) STORED,
    `cancel_reason` VARCHAR(512) DEFAULT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `completed_at` DATETIME DEFAULT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_trade_order_no` (`order_no`),
    UNIQUE KEY `uk_trade_order_active_item_buyer` (`item_id`, `buyer_id`, `in_progress_key`),
    KEY `idx_trade_order_buyer_status` (`buyer_id`, `status`),
    KEY `idx_trade_order_seller_status` (`seller_id`, `status`),
    CONSTRAINT `chk_trade_order_amount` CHECK (`amount` > 0),
    CONSTRAINT `chk_trade_order_parties` CHECK (`buyer_id` <> `seller_id`)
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
    `reason` VARCHAR(128) NOT NULL,
    `description` VARCHAR(1000) DEFAULT NULL,
    `evidence_urls` TEXT DEFAULT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING',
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
