package com.monster.wallpaper.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.monster.wallpaper.entity.ImageComment;

/**
 * 评论服务接口
 */
public interface ImageCommentService {

    /**
     * 发表主评论
     */
    ImageComment addComment(Long imageId, Long userId, String content);

    /**
     * 回复评论
     */
    ImageComment addReply(Long imageId, Long userId, Long replyToId, String content);

    /**
     * 删除评论及其所有回复
     */
    boolean deleteComment(Long commentId, Long userId);

    /**
     * 分页查询图片的所有评论（主评论 + 回复，按时间倒序）
     */
    Page<ImageComment> pageComments(Long imageId, int pageNum, int pageSize);

    /**
     * 查询回复列表
     */
    java.util.List<ImageComment> getReplies(Long commentId);
}
