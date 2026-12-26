-- ============================================================
-- VIP 功能相关数据库变更（兼容旧版 is_vip → 新版 vip_level 多档套餐）
-- ============================================================

-- 若存在旧的 is_vip 字段，先删除
ALTER TABLE `user` DROP COLUMN IF EXISTS `is_vip`;

-- 新增 VIP 多档套餐相关字段（若已存在则跳过）
ALTER TABLE `user`
    ADD COLUMN IF NOT EXISTS `balance`              DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '账户余额（元）',
    ADD COLUMN IF NOT EXISTS `vip_level`            INT            NOT NULL DEFAULT 0 COMMENT 'VIP等级：0非VIP/1黄金月卡/2铂金季卡/3钻石年卡/4至尊永久',
    ADD COLUMN IF NOT EXISTS `vip_expire_time`      DATETIME       DEFAULT NULL COMMENT 'VIP到期时间（NULL表示永久或非VIP）',
    ADD COLUMN IF NOT EXISTS `video_download_count`  INT            NOT NULL DEFAULT 0 COMMENT '今日视频下载次数（每日自动重置）',
    ADD COLUMN IF NOT EXISTS `video_download_date`   DATE           DEFAULT NULL COMMENT '今日视频下载计数日期（用于跨天重置）';

-- 给 admin 用户初始化余额用于演示（可选）
UPDATE `user` SET `balance` = 500.00 WHERE `username` = 'admin';

-- 说明：
-- 1. vip_level = 0 表示非 VIP；> 0 且有 vip_expire_time（或至尊永久为 NULL）表示有效 VIP
-- 2. 套餐详情由应用层枚举 com.monster.wallpaper.enums.VipPlan 维护，无需数据库字典表
-- 3. 如需更详细的变更记录，请执行 vip_plans.sql
