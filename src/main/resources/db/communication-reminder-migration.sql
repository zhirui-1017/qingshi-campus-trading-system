USE `qingshi`;

ALTER TABLE `user`
    ADD COLUMN `message_reminder_enabled` TINYINT(1) NOT NULL DEFAULT 1
        COMMENT '是否开启新消息订阅提醒'
        AFTER `credit_score`;
