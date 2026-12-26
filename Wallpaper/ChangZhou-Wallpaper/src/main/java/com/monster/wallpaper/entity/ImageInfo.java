package com.monster.wallpaper.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 图片信息实体类
 */
@Data
@TableName("image_info")
public class ImageInfo {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 创建者用户ID（AI生成或用户上传） */
    private Long userId;

    /** 是否AI生成：1是 0否 */
    private Integer isAi;

    /** 图片名称 */
    private String imageName;

    /** 图片分类：avatar头像 / wallpaper壁纸 / 4k 4K超清 / anime动漫 */
    private String imageCategory;

    /** 图片存储路径（相对路径） */
    private String imagePath;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 上传时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime uploadTime;

    /** 浏览次数 */
    private Integer viewCount;

    /** 点赞次数 */
    private Integer likeCount;

    /** 是否启用：1启用 0禁用 */
    private Integer isEnabled;

    /** 当前登录用户是否已点赞（非数据库字段，运行时填充） */
    @TableField(exist = false)
    private Boolean liked;

    /** 当前登录用户是否已收藏（非数据库字段，运行时填充；与点赞同数据源） */
    @TableField(exist = false)
    private Boolean favorited;
}
