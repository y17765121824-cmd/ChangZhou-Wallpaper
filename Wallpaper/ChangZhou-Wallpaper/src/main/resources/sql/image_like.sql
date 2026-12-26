-- ============================================================
-- 点赞功能相关数据库变更
-- ============================================================

-- 1. image_info 表新增 like_count 字段（若已存在请跳过）
ALTER TABLE `image_info`
    ADD COLUMN `like_count` INT NOT NULL DEFAULT 0 COMMENT '点赞次数' AFTER `view_count`;

-- 2. 新建图片点赞记录表
DROP TABLE IF EXISTS `image_like`;
CREATE TABLE `image_like` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `user_id`     BIGINT UNSIGNED NOT NULL COMMENT '点赞用户ID',
    `image_id`    BIGINT UNSIGNED NOT NULL COMMENT '被点赞的图片ID',
    `create_time` DATETIME        DEFAULT CURRENT_TIMESTAMP COMMENT '点赞时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_image` (`user_id`, `image_id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_image_id` (`image_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '图片点赞记录表';

-- 说明：
-- 1. uk_user_image 联合唯一索引保证同一用户对同一作品只能点赞一次
-- 2. idx_user_id 用于快速查询某用户的点赞列表
-- 3. idx_image_id 用于快速统计某图片的点赞数 / 查询点赞该图片的用户
