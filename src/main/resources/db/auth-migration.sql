USE `qingshi`;

-- Existing databases created from the skeleton need these changes once.
ALTER TABLE `user`
    MODIFY COLUMN `student_no` VARCHAR(32) DEFAULT NULL,
    MODIFY COLUMN `phone` VARCHAR(20) DEFAULT NULL,
    MODIFY COLUMN `password` VARCHAR(100) DEFAULT NULL COMMENT 'BCrypt hash',
    ADD COLUMN `openid` VARCHAR(128) DEFAULT NULL COMMENT '微信 openid' AFTER `id`,
    ADD COLUMN `real_name` VARCHAR(64) DEFAULT NULL AFTER `student_no`,
    ADD COLUMN `grade` VARCHAR(32) DEFAULT NULL AFTER `password`,
    ADD COLUMN `bio` VARCHAR(500) DEFAULT NULL AFTER `campus_id`;

UPDATE `user`
SET `openid` = CONCAT('legacy_', `id`)
WHERE `openid` IS NULL;

ALTER TABLE `user`
    MODIFY COLUMN `openid` VARCHAR(128) NOT NULL COMMENT '微信 openid',
    ADD UNIQUE KEY `uk_user_openid` (`openid`);

CREATE TABLE IF NOT EXISTS `auth_apply` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT UNSIGNED NOT NULL,
    `student_no` VARCHAR(32) NOT NULL,
    `real_name` VARCHAR(64) NOT NULL,
    `evidence_url` VARCHAR(512) NOT NULL,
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
