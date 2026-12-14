USE `qingshi`;

ALTER TABLE `user`
    MODIFY COLUMN `openid` VARCHAR(128) DEFAULT NULL COMMENT '微信 openid',
    ADD COLUMN `campus_email` VARCHAR(128) DEFAULT NULL AFTER `real_name`,
    ADD COLUMN `delivery_location` VARCHAR(255) DEFAULT NULL COMMENT '默认校内交付地点' AFTER `campus_id`,
    ADD UNIQUE KEY `uk_user_campus_email` (`campus_email`);

ALTER TABLE `auth_apply`
    MODIFY COLUMN `student_no` VARCHAR(32) DEFAULT NULL,
    ADD COLUMN `campus_email` VARCHAR(128) DEFAULT NULL AFTER `student_no`,
    MODIFY COLUMN `evidence_url` VARCHAR(512) DEFAULT NULL;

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
