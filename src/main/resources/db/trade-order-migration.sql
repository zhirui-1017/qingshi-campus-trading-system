USE `qingshi`;

-- Run once against a database created from the old project skeleton.
-- The skeleton trade_order table was only a placeholder and had no write API.
-- Existing placeholder rows, if any, are converted to the new status values.
ALTER TABLE `trade_order`
    DROP INDEX `uk_trade_order_active_item_buyer`,
    DROP INDEX `idx_trade_order_buyer_status`,
    DROP INDEX `idx_trade_order_seller_status`,
    DROP COLUMN `in_progress_key`;

ALTER TABLE `trade_order`
    MODIFY COLUMN `status` ENUM(
        'PENDING_CONFIRMATION',
        'IN_PROGRESS',
        'COMPLETED',
        'CANCELLED',
        'CLOSED',
        'PENDING_SELLER',
        'TO_DELIVER',
        'DELIVERING',
        'AFTER_SALE'
    ) NOT NULL DEFAULT 'PENDING_SELLER',
    CHANGE COLUMN `trade_method` `delivery_method` VARCHAR(32) DEFAULT NULL,
    CHANGE COLUMN `created_at` `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHANGE COLUMN `completed_at` `complete_time` DATETIME DEFAULT NULL,
    ADD COLUMN `remark` VARCHAR(512) DEFAULT NULL AFTER `cancel_reason`,
    ADD COLUMN `confirm_time` DATETIME DEFAULT NULL AFTER `create_time`,
    ADD COLUMN `deliver_time` DATETIME DEFAULT NULL AFTER `confirm_time`;

UPDATE `trade_order`
SET `status` = CASE `status`
    WHEN 'PENDING_CONFIRMATION' THEN 'PENDING_SELLER'
    WHEN 'IN_PROGRESS' THEN 'TO_DELIVER'
    WHEN 'CLOSED' THEN 'CANCELLED'
    ELSE `status`
END;

UPDATE `trade_order`
SET `delivery_method` = 'FACE_TO_FACE'
WHERE `delivery_method` IS NULL OR TRIM(`delivery_method`) = '';

ALTER TABLE `trade_order`
    MODIFY COLUMN `status` ENUM(
        'PENDING_SELLER',
        'TO_DELIVER',
        'DELIVERING',
        'COMPLETED',
        'CANCELLED',
        'AFTER_SALE'
    ) NOT NULL DEFAULT 'PENDING_SELLER',
    MODIFY COLUMN `delivery_method` VARCHAR(32) NOT NULL,
    ADD COLUMN `campus_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '订单所属校区' AFTER `seller_id`,
    ADD COLUMN `buyer_delivery_info` VARCHAR(512) DEFAULT NULL COMMENT '买方登记的交付信息' AFTER `delivery_info`,
    ADD COLUMN `buyer_delivery_time` DATETIME DEFAULT NULL AFTER `buyer_delivery_info`,
    ADD COLUMN `active_key` TINYINT GENERATED ALWAYS AS (
        CASE
            WHEN `status` IN ('PENDING_SELLER', 'TO_DELIVER', 'DELIVERING', 'AFTER_SALE') THEN 1
            ELSE NULL
        END
    ) STORED AFTER `status`,
    ADD UNIQUE KEY `uk_trade_order_active_item` (`item_id`, `active_key`),
    ADD KEY `idx_trade_order_item_buyer_status` (`item_id`, `buyer_id`, `status`),
    ADD KEY `idx_trade_order_buyer_status_time` (`buyer_id`, `status`, `create_time`),
    ADD KEY `idx_trade_order_seller_status_time` (`seller_id`, `status`, `create_time`),
    ADD KEY `idx_trade_order_campus_time` (`campus_id`, `create_time`),
    ADD KEY `idx_trade_order_pending_time` (`status`, `create_time`);

UPDATE `trade_order` o
JOIN `item` i ON i.`id` = o.`item_id`
SET o.`campus_id` = i.`campus_id`
WHERE o.`campus_id` IS NULL;

CREATE TABLE IF NOT EXISTS `trade_order_trace` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `order_id` BIGINT UNSIGNED NOT NULL,
    `operator_id` BIGINT UNSIGNED DEFAULT NULL,
    `operator_role` VARCHAR(20) NOT NULL,
    `action` VARCHAR(32) NOT NULL,
    `from_status` VARCHAR(32) DEFAULT NULL,
    `to_status` VARCHAR(32) DEFAULT NULL,
    `description` VARCHAR(1000) DEFAULT NULL,
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_trade_order_trace_order_time` (`order_id`, `create_time`),
    KEY `idx_trade_order_trace_operator_time` (`operator_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
