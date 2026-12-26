-- 下载记录表
DROP TABLE IF EXISTS `download_record`;
CREATE TABLE `download_record` (
    `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `user_id`       BIGINT UNSIGNED NOT NULL COMMENT '下载用户ID',
    `image_id`      BIGINT UNSIGNED NOT NULL COMMENT '被下载的资源ID',
    `image_name`    VARCHAR(255)    DEFAULT NULL COMMENT '资源名称（快照）',
    `image_category` VARCHAR(32)    DEFAULT NULL COMMENT '资源分类（快照）',
    `download_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '下载时间',
    PRIMARY KEY (`id`),
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_image_id` (`image_id`),
    INDEX `idx_download_time` (`download_time`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '下载记录表';
