USE `qingshi`;

-- Run once after item-migration.sql.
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

-- Append REJECTED at the end so existing enum indexes stay stable.
ALTER TABLE `item`
    MODIFY COLUMN `status` ENUM(
        'DRAFT',
        'PENDING',
        'ON_SALE',
        'RESERVED',
        'SOLD',
        'OFF_SHELF',
        'VIOLATION',
        'REJECTED'
    ) NOT NULL DEFAULT 'PENDING',
    ADD COLUMN `reject_reason` VARCHAR(512) DEFAULT NULL AFTER `audit_status`,
    ADD COLUMN `reviewer_id` BIGINT UNSIGNED DEFAULT NULL AFTER `reject_reason`,
    ADD COLUMN `reviewed_at` DATETIME DEFAULT NULL AFTER `reviewer_id`,
    ADD INDEX `idx_item_status_view_count` (`status`, `view_count`);
