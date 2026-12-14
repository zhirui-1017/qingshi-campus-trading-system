USE `qingshi`;

-- Run once against a database initialized from the earlier project skeleton.
-- The placeholder message table had no implemented write endpoint and its
-- conversation_id was a VARCHAR. Keep existing message rows only when they can
-- be converted to BIGINT conversation IDs.
ALTER TABLE `message`
    MODIFY COLUMN `conversation_id` BIGINT UNSIGNED NOT NULL,
    CHANGE COLUMN `message_type` `msg_type` VARCHAR(20) NOT NULL DEFAULT 'TEXT',
    CHANGE COLUMN `created_at` `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD INDEX `idx_message_conversation_id` (`conversation_id`, `id`),
    ADD CONSTRAINT `chk_message_type` CHECK (`msg_type` IN ('TEXT', 'IMAGE')),
    ADD CONSTRAINT `chk_message_parties` CHECK (`sender_id` <> `receiver_id`);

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
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_review_order_reviewer` (`order_id`, `reviewer_id`),
    KEY `idx_review_reviewee_created` (`reviewee_id`, `created_at`),
    CONSTRAINT `chk_review_rating` CHECK (`rating` BETWEEN 1 AND 5),
    CONSTRAINT `chk_review_parties` CHECK (`reviewer_id` <> `reviewee_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE `credit_log`
    CHANGE COLUMN `change_value` `delta` INT NOT NULL,
    ADD COLUMN `ref_id` BIGINT UNSIGNED DEFAULT NULL AFTER `reason`,
    CHANGE COLUMN `created_at` `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD INDEX `idx_credit_log_user_reason_ref` (`user_id`, `reason`, `ref_id`);

UPDATE `user`
SET `credit_score` = LEAST(200, GREATEST(0, `credit_score`));

ALTER TABLE `user`
    DROP CHECK `chk_user_credit_score`,
    ADD CONSTRAINT `chk_user_credit_score` CHECK (`credit_score` BETWEEN 0 AND 200);
