-- 用户表
DROP TABLE IF EXISTS `user`;
CREATE TABLE `user` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `username`    VARCHAR(64)     NOT NULL COMMENT '用户名',
    `password`    VARCHAR(128)    NOT NULL COMMENT '密码',
    `nickname`    VARCHAR(64)     DEFAULT NULL COMMENT '昵称',
    `create_time` DATETIME        DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `is_enabled`  TINYINT(1)      NOT NULL DEFAULT 1 COMMENT '是否启用：1启用 0禁用',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '用户表';

-- 初始用户：admin / 123456（BCrypt 加密，Spring Security BCryptPasswordEncoder 生成）
INSERT INTO `user` (`username`, `password`, `nickname`)
VALUES ('admin', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', '管理员');
