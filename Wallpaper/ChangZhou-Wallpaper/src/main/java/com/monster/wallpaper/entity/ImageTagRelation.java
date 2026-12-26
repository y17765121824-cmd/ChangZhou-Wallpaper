package com.monster.wallpaper.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 图片-标签关联（多对多）
 */
@Data
@TableName("image_tag_relation")
public class ImageTagRelation {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 图片ID */
    private Long imageId;

    /** 标签ID */
    private Long tagId;
}
