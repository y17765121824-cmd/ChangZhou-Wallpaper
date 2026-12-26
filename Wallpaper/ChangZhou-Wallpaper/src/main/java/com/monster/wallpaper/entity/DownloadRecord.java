package com.monster.wallpaper.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 下载记录实体
 */
@Data
@TableName("download_record")
public class DownloadRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 下载用户 ID */
    private Long userId;

    /** 被下载的资源 ID */
    private Long imageId;

    /** 资源名称（快照，资源删除后仍保留） */
    private String imageName;

    /** 资源分类（快照） */
    private String imageCategory;

    /** 下载时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime downloadTime;
}
