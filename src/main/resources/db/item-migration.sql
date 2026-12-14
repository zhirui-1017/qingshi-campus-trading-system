USE `qingshi`;

-- Run once against a database created before the item module migration.
-- Step 1 keeps both values valid while existing data is converted.
ALTER TABLE `item`
    MODIFY COLUMN `status` ENUM(
        'DRAFT',
        'PENDING_REVIEW',
        'ON_SALE',
        'RESERVED',
        'SOLD',
        'OFF_SHELF',
        'VIOLATION',
        'PENDING'
    ) NOT NULL DEFAULT 'DRAFT';

UPDATE `item`
SET `status` = 'PENDING'
WHERE `status` = 'PENDING_REVIEW';

ALTER TABLE `item`
    MODIFY COLUMN `status` ENUM(
        'DRAFT',
        'PENDING',
        'ON_SALE',
        'RESERVED',
        'SOLD',
        'OFF_SHELF',
        'VIOLATION'
    ) NOT NULL DEFAULT 'PENDING',
    DROP INDEX `idx_item_campus_status`,
    ADD INDEX `idx_item_status` (`status`),
    ADD INDEX `idx_item_campus_id` (`campus_id`);
