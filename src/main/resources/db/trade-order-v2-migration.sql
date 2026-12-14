USE `qingshi`;

-- Run once only when trade_order was created by the first version of
-- trade-order-migration.sql. Fresh databases should use schema.sql directly.
ALTER TABLE `trade_order`
    ADD COLUMN `campus_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '订单所属校区' AFTER `seller_id`,
    ADD COLUMN `buyer_delivery_info` VARCHAR(512) DEFAULT NULL COMMENT '买方登记的交付信息' AFTER `delivery_info`,
    ADD COLUMN `buyer_delivery_time` DATETIME DEFAULT NULL AFTER `buyer_delivery_info`,
    ADD KEY `idx_trade_order_campus_time` (`campus_id`, `create_time`);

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
