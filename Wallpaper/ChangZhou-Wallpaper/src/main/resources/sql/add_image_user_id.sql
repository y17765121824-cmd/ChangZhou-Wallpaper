-- ============================================================
-- 新增 user_id 字段到 image_info 表（记录作品归属用户）
-- ============================================================
ALTER TABLE `image_info`
    ADD COLUMN `user_id` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建者用户ID' AFTER `id`;
