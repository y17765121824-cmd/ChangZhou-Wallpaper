package com.monster.wallpaper.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通知实体
 */
@Data
@TableName("notification")
public class Notification {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 接收用户ID */
    private Long userId;

    /** 通知类型：like=有人点赞 / comment=有人评论 / system=系统消息 */
    private String type;

    /** 通知标题 */
    private String title;

    /** 通知内容摘要 */
    private String content;

    /** 关联的资源ID（如被点赞的图片ID） */
    private Long relatedId;

    /** 是否已读 */
    private Boolean isRead;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;
}
