-- ============================================================
-- 补齐历史数据的 user_id 和 is_ai 字段
-- 用于已将图片存入 ai 暂存区的历史记录
-- 注意：只影响 category='ai' 的记录，不影响已存入正式分类的作品
-- ============================================================

-- 1. 将分类为 'ai' 的历史记录标记为 AI 生成，并设置 user_id 为 0（暂无归属）
UPDATE `image_info`
SET `is_ai` = 1
WHERE `image_category` = 'ai';

-- 2. 将分类为 'ai' 且 user_id 为 0 的记录统一设置 user_id（如需归属到特定用户，可手动修改）
-- 示例：将所有 AI 暂存作品归属到 admin 用户（id=1）
-- UPDATE `image_info` SET `user_id` = 1 WHERE `user_id` = 0 AND `is_ai` = 1;
