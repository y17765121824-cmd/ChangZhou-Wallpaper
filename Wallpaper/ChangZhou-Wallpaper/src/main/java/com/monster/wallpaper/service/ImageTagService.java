package com.monster.wallpaper.service;

import java.util.List;

/**
 * 标签服务接口
 */
public interface ImageTagService {

    /**
     * 获取所有标签（按使用次数降序）
     */
    List<java.util.Map<String, Object>> getAllTags();

    /**
     * 根据图片ID查询关联标签
     */
    List<String> getTagsByImageId(Long imageId);

    /**
     * 为图片添加标签（如存在则复用，不存在则创建）
     */
    void addTagToImage(Long imageId, String tagName);

    /**
     * 移除图片的指定标签
     */
    void removeTagFromImage(Long imageId, String tagName);

    /**
     * 为图片设置标签列表（会替换原有标签）
     */
    void setTagsForImage(Long imageId, List<String> tagNames);

    // getById(Long id) 不在此声明：直接使用 IService 父接口提供的 getById(Serializable id)
}
