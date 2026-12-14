USE `qingshi`;

SET NAMES utf8mb4;

-- 举报与后台管理模块迁移脚本。
-- 全新数据库直接执行 schema.sql 即可；已有数据库执行本脚本。
-- 脚本中的列、索引均先查询 information_schema 再变更，可重复执行。
--
-- 商品审核字段说明：
-- 阶段三已经使用 reject_reason（审核意见）、reviewer_id（审核人）、reviewed_at（审核时间），
-- 本模块沿用既有字段名，避免破坏 ItemMapper 与 ItemService，不重复增加 audit_* 列。
-- 商品驳回状态沿用阶段三已补充的 REJECTED（审核驳回），违规下架统一使用 VIOLATION。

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

INSERT IGNORE INTO `campus` (`name`, `status`, `sort_order`)
VALUES ('主校区', 'ENABLED', 1);

INSERT IGNORE INTO `category` (`parent_id`, `name`, `sort_order`, `status`)
VALUES (0, '教材书籍', 1, 'ENABLED'),
       (0, '数码电子', 2, 'ENABLED'),
       (0, '生活用品', 3, 'ENABLED'),
       (0, '文体器材', 4, 'ENABLED');

DROP PROCEDURE IF EXISTS `qs_add_column_if_missing`;

DELIMITER $$
CREATE PROCEDURE `qs_add_column_if_missing`(
    IN p_table VARCHAR(64),
    IN p_column VARCHAR(64),
    IN p_definition VARCHAR(1000)
)
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = p_table
          AND COLUMN_NAME = p_column
    ) THEN
        SET @qs_sql = CONCAT(
            'ALTER TABLE `', p_table, '` ADD COLUMN `', p_column, '` ', p_definition
        );
        PREPARE qs_stmt FROM @qs_sql;
        EXECUTE qs_stmt;
        DEALLOCATE PREPARE qs_stmt;
    END IF;
END$$
DELIMITER ;

CALL `qs_add_column_if_missing`(
    'user',
    'status_reason',
    'VARCHAR(512) DEFAULT NULL COMMENT ''封禁或解封原因'' AFTER `status`'
);
CALL `qs_add_column_if_missing`(
    'user',
    'status_updated_by',
    'BIGINT UNSIGNED DEFAULT NULL COMMENT ''最近一次状态调整管理员 ID'' AFTER `status_reason`'
);
CALL `qs_add_column_if_missing`(
    'user',
    'status_updated_at',
    'DATETIME DEFAULT NULL COMMENT ''最近一次状态调整时间'' AFTER `status_updated_by`'
);

CALL `qs_add_column_if_missing`(
    'report',
    'campus_id',
    'BIGINT UNSIGNED DEFAULT NULL COMMENT ''举报所属校区'' AFTER `target_id`'
);
CALL `qs_add_column_if_missing`(
    'report',
    'handle_action',
    'VARCHAR(20) DEFAULT NULL COMMENT ''IGNORE/WARN/TAKEDOWN/LIMIT/BAN'' AFTER `status`'
);

-- 若阶段三商品审核迁移尚未执行，这里补齐其审核字段。
CALL `qs_add_column_if_missing`(
    'item',
    'reject_reason',
    'VARCHAR(512) DEFAULT NULL AFTER `audit_status`'
);
CALL `qs_add_column_if_missing`(
    'item',
    'reviewer_id',
    'BIGINT UNSIGNED DEFAULT NULL AFTER `reject_reason`'
);
CALL `qs_add_column_if_missing`(
    'item',
    'reviewed_at',
    'DATETIME DEFAULT NULL AFTER `reviewer_id`'
);

DROP PROCEDURE IF EXISTS `qs_add_index_if_missing`;

DELIMITER $$
CREATE PROCEDURE `qs_add_index_if_missing`(
    IN p_table VARCHAR(64),
    IN p_index VARCHAR(64),
    IN p_columns VARCHAR(512)
)
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = p_table
          AND INDEX_NAME = p_index
    ) THEN
        SET @qs_sql = CONCAT(
            'ALTER TABLE `', p_table, '` ADD INDEX `', p_index, '` (', p_columns, ')'
        );
        PREPARE qs_stmt FROM @qs_sql;
        EXECUTE qs_stmt;
        DEALLOCATE PREPARE qs_stmt;
    END IF;
END$$
DELIMITER ;

CALL `qs_add_index_if_missing`(
    'report',
    'idx_report_target',
    '`target_type`, `target_id`'
);
CALL `qs_add_index_if_missing`(
    'report',
    'idx_report_status_created',
    '`status`, `created_at`'
);

DROP PROCEDURE IF EXISTS `qs_add_column_if_missing`;
DROP PROCEDURE IF EXISTS `qs_add_index_if_missing`;
