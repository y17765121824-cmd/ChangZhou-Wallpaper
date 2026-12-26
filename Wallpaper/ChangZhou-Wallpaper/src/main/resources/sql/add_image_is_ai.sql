-- ============================================================
-- 新增 is_ai 字段到 image_info 表（标记是否为 AI 生成内容）
-- 用于"我的作品"只展示 AI 生成的图片和视频
-- ============================================================
ALTER TABLE `image_info`
    ADD COLUMN `is_ai` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否AI生成：1是 0否' AFTER `user_id`;
