package com.monster.wallpaper.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.monster.wallpaper.entity.ImageComment;
import com.monster.wallpaper.mapper.ImageCommentMapper;
import com.monster.wallpaper.service.ImageCommentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ImageCommentServiceImpl implements ImageCommentService {

    private final ImageCommentMapper commentMapper;

    @Override
    public ImageComment addComment(Long imageId, Long userId, String content) {
        if (content == null || content.isBlank()) return null;
        ImageComment comment = new ImageComment();
        comment.setImageId(imageId);
        comment.setUserId(userId);
        comment.setContent(content.trim());
        comment.setReplyToId(null);
        commentMapper.insert(comment);
        return comment;
    }

    @Override
    public ImageComment addReply(Long imageId, Long userId, Long replyToId, String content) {
        if (content == null || content.isBlank()) return null;
        // 校验回复的评论存在且属于同一张图片
        ImageComment parent = commentMapper.selectById(replyToId);
        if (parent == null || !parent.getImageId().equals(imageId)) {
            throw new IllegalArgumentException("回复的目标评论不存在");
        }
        ImageComment reply = new ImageComment();
        reply.setImageId(imageId);
        reply.setUserId(userId);
        reply.setContent(content.trim());
        reply.setReplyToId(replyToId);
        commentMapper.insert(reply);
        return reply;
    }

    @Override
    public boolean deleteComment(Long commentId, Long userId) {
        ImageComment comment = commentMapper.selectById(commentId);
        if (comment == null || !comment.getUserId().equals(userId)) return false;

        // 删除该评论的所有回复
        commentMapper.delete(new LambdaQueryWrapper<ImageComment>().eq(ImageComment::getReplyToId, commentId));
        // 删除主评论
        return commentMapper.deleteById(commentId) > 0;
    }

    @Override
    public Page<ImageComment> pageComments(Long imageId, int pageNum, int pageSize) {
        Page<ImageComment> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<ImageComment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImageComment::getImageId, imageId)
                .isNull(ImageComment::getReplyToId)
                .orderByDesc(ImageComment::getCreateTime);
        Page<ImageComment> result = commentMapper.selectPage(page, wrapper);

        // 为每个主评论填充回复
        List<ImageComment> records = result.getRecords();
        if (!records.isEmpty()) {
            List<Long> mainIds = records.stream().map(ImageComment::getId).collect(Collectors.toList());
            LambdaQueryWrapper<ImageComment> replyWrapper = new LambdaQueryWrapper<>();
            replyWrapper.in(ImageComment::getReplyToId, mainIds)
                    .orderByAsc(ImageComment::getCreateTime);
            List<ImageComment> replies = commentMapper.selectList(replyWrapper);

            java.util.Map<Long, List<ImageComment>> repliesByParent = replies.stream()
                    .collect(Collectors.groupingBy(ImageComment::getReplyToId));
            records.forEach(c -> c.setReplies(repliesByParent.getOrDefault(c.getId(), List.of())));
        }
        return result;
    }

    @Override
    public List<ImageComment> getReplies(Long commentId) {
        LambdaQueryWrapper<ImageComment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImageComment::getReplyToId, commentId)
                .orderByAsc(ImageComment::getCreateTime);
        return commentMapper.selectList(wrapper);
    }
}
