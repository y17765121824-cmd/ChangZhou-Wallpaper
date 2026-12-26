package com.monster.wallpaper.dto;

import lombok.Data;

/**
 * 图片分页查询参数
 */
@Data
public class ImageQueryDTO {

    /** 页码，默认1 */
    private Integer pageNum = 1;

    /** 每页条数，默认10 */
    private Integer pageSize = 10;

    /** 分类筛选：avatar / wallpaper / 4k / anime / video，null 表示不筛选 */
    private String imageCategory;

    /** 是否只查启用：true只查启用，null表示不过滤 */
    private Boolean onlyEnabled;

    /** 关键词搜索：按图片名称模糊匹配 */
    private String keyword;

    /** 排序方式：newest最新 / hot浏览最多 / size文件最大 */
    private String sort;

    /** 是否排除视频分类（用于非VIP用户在"全部"视图下隐藏VIP内容） */
    private Boolean excludeVideo;
}
