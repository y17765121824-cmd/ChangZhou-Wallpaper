package com.monster.wallpaper.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 图片评论实体
 */
@Data
@TableName("image_comment")
public class ImageComment {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属图片ID */
    private Long imageId;

    /** 评论用户ID */
    private Long userId;

    /** 评论内容 */
    private String content;

    /** 回复的目标评论ID（null 表示主评论） */
    private Long replyToId;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    /** 回复列表（非数据库字段，运行时填充） */
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private java.util.List<ImageComment> replies;
}
