-- ============================================================
-- VIP 多档套餐功能数据库变更
-- ============================================================

-- 1. 移除旧的 is_vip 字段（若存在），新增多档 VIP 相关字段
-- 注意：如已执行过 vip.sql 添加过 is_vip 字段，需要先 DROP
ALTER TABLE `user` DROP COLUMN IF EXISTS `is_vip`;

ALTER TABLE `user`
    ADD COLUMN `vip_level`              INT            NOT NULL DEFAULT 0 COMMENT 'VIP等级：0非VIP/1黄金月卡/2铂金季卡/3钻石年卡/4至尊永久' AFTER `balance`,
    ADD COLUMN `vip_expire_time`        DATETIME        DEFAULT NULL COMMENT 'VIP到期时间（NULL表示永久或非VIP）' AFTER `vip_level`,
    ADD COLUMN `video_download_count`   INT            NOT NULL DEFAULT 0 COMMENT '今日视频下载次数（每日自动重置）' AFTER `vip_expire_time`,
    ADD COLUMN `video_download_date`    DATE            DEFAULT NULL COMMENT '今日视频下载计数日期（用于跨天重置）' AFTER `video_download_count`;

-- 给 admin 用户初始化余额用于演示（可选）
UPDATE `user` SET `balance` = 500.00 WHERE `username` = 'admin';

-- 说明：
-- 1. vip_level = 0 表示非 VIP
-- 2. vip_expire_time 为 NULL 时：若 vip_level > 0 表示永久，否则非VIP
-- 3. video_download_count 每日自动重置：检查时若 video_download_date != 今天则重置为 0
-- 4. 至尊永久 (vip_level=4) 视频下载无限制，dailyVideoLimit = -1

-- 套餐说明（应用层枚举 com.monster.wallpaper.enums.VipPlan 维护）：
-- +--------+----------+--------+----------+------------------+
-- | level  | 套餐名称 | 天数   | 价格(元) | 视频每日下载次数  |
-- +--------+----------+--------+----------+------------------+
-- |   1    | 黄金月卡 |  30    |   38     |       10         |
-- |   2    | 铂金季卡 |  90    |  108     |       15         |
-- |   3    | 钻石年卡 |  365   |  168     |       20         |
-- |   4    | 至尊永久 |  永久  |  288     |     无限制        |
-- +--------+----------+--------+----------+------------------+
