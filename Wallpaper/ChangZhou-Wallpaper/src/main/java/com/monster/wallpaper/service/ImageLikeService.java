package com.monster.wallpaper.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.monster.wallpaper.entity.ImageInfo;
import com.monster.wallpaper.entity.ImageLike;

import java.util.List;
import java.util.Set;

/**
 * 图片点赞服务接口
 */
public interface ImageLikeService extends IService<ImageLike> {

    /**
     * 点赞（同一用户对同一作品只能点赞一次）
     *
     * @param userId  用户ID
     * @param imageId 图片ID
     * @return true=点赞成功；false=已点赞过（幂等）
     */
    boolean like(Long userId, Long imageId);

    /**
     * 取消点赞
     *
     * @param userId  用户ID
     * @param imageId 图片ID
     * @return true=取消成功；false=原本未点赞
     */
    boolean unlike(Long userId, Long imageId);

    /**
     * 切换点赞状态
     *
     * @param userId  用户ID
     * @param imageId 图片ID
     * @return 当前是否处于已点赞状态
     */
    boolean toggleLike(Long userId, Long imageId);

    /**
     * 判断用户是否已点赞某图片
     */
    boolean isLiked(Long userId, Long imageId);

    /**
     * 批量查询用户已点赞的图片ID集合
     *
     * @param userId   用户ID
     * @param imageIds 图片ID列表
     * @return 已点赞的图片ID集合
     */
    Set<Long> findLikedImageIds(Long userId, List<Long> imageIds);

    /**
     * 分页查询当前用户点赞过的图片（按点赞时间倒序）
     *
     * @param userId   用户ID
     * @param pageNum  页码
     * @param pageSize 每页大小
     * @return 图片分页结果
     */
    Page<ImageInfo> pageMyLiked(Long userId, Integer pageNum, Integer pageSize);
}
