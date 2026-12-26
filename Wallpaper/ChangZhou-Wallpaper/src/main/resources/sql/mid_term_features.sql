-- ============================================================
-- 中期功能数据库变更
-- ============================================================

-- 1. 标签表
DROP TABLE IF EXISTS `image_tag`;
CREATE TABLE `image_tag` (
    `id`          INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `tag_name`    VARCHAR(50)  NOT NULL COMMENT '标签名称',
    `usage_count` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '使用次数',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_tag_name` (`tag_name`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '标签表';

-- 2. 图片-标签关联表
DROP TABLE IF EXISTS `image_tag_relation`;
CREATE TABLE `image_tag_relation` (
    `id`         INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `image_id`   BIGINT UNSIGNED NOT NULL COMMENT '图片ID',
    `tag_id`     INT UNSIGNED NOT NULL COMMENT '标签ID',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_image_tag` (`image_id`, `tag_id`),
    INDEX `idx_image_id` (`image_id`),
    INDEX `idx_tag_id` (`tag_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '图片标签关联表';

-- 3. 评论表
DROP TABLE IF EXISTS `image_comment`;
CREATE TABLE `image_comment` (
    `id`         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `image_id`   BIGINT UNSIGNED NOT NULL COMMENT '图片ID',
    `user_id`    BIGINT UNSIGNED NOT NULL COMMENT '评论用户ID',
    `content`    TEXT           NOT NULL COMMENT '评论内容',
    `reply_to_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '回复的评论ID（null表示主评论）',
    `create_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    INDEX `idx_image_id` (`image_id`),
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_reply_to_id` (`reply_to_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '图片评论表';

-- 4. 通知表
DROP TABLE IF EXISTS `notification`;
CREATE TABLE `notification` (
    `id`         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `user_id`    BIGINT UNSIGNED NOT NULL COMMENT '接收用户ID',
    `type`       VARCHAR(20)    NOT NULL COMMENT '通知类型：like/comment/system',
    `title`      VARCHAR(100)   NOT NULL COMMENT '通知标题',
    `content`    VARCHAR(500)   DEFAULT NULL COMMENT '通知内容',
    `related_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '关联资源ID',
    `is_read`    TINYINT(1)     NOT NULL DEFAULT 0 COMMENT '是否已读：0未读 1已读',
    `create_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_is_read` (`is_read`),
    INDEX `idx_create_time` (`create_time`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '通知表';
