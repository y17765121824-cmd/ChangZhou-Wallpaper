package com.monster.wallpaper.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 标签实体
 */
@Data
@TableName("image_tag")
public class ImageTag {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 标签名称（唯一） */
    private String tagName;

    /** 被使用次数（用于热门排序） */
    private Integer usageCount;
}
