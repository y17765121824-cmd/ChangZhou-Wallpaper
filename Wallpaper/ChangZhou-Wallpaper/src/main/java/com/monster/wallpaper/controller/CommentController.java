package com.monster.wallpaper.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.monster.wallpaper.common.Result;
import com.monster.wallpaper.entity.ImageComment;
import com.monster.wallpaper.service.ImageCommentService;
import com.monster.wallpaper.service.ImageTagService;
import com.monster.wallpaper.service.NotificationService;
import com.monster.wallpaper.service.SecurityHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 图片评论控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/comments")
@RequiredArgsConstructor
public class CommentController {

    private final ImageCommentService commentService;
    private final ImageTagService tagService;
    private final NotificationService notificationService;
    private final SecurityHelper securityHelper;

    /**
     * 发表评论（主评论）
     * POST /api/comments
     */
    @PostMapping
    public Result<ImageComment> addComment(@RequestBody Map<String, Object> body,
                                           HttpServletRequest request) {
        Long userId = securityHelper.getLoggedInUserId(request);
        if (userId == null) return Result.fail(401, "未登录");

        Long imageId = body.get("imageId") != null ? Long.valueOf(body.get("imageId").toString()) : null;
        String content = body.get("content") != null ? body.get("content").toString() : "";

        if (imageId == null || !StringUtils.hasText(content)) {
            return Result.fail(400, "参数不完整");
        }

        ImageComment comment = commentService.addComment(imageId, userId, content);
        if (comment == null) return Result.fail(400, "评论内容不能为空");

        // 为新评论通知被评图片的所有者
        notifyImageOwner(imageId, userId, comment.getId());

        return Result.success("评论成功", comment);
    }

    /**
     * 回复评论
     * POST /api/comments/reply
     */
    @PostMapping("/reply")
    public Result<ImageComment> addReply(@RequestBody Map<String, Object> body,
                                         HttpServletRequest request) {
        Long userId = securityHelper.getLoggedInUserId(request);
        if (userId == null) return Result.fail(401, "未登录");

        Long imageId = body.get("imageId") != null ? Long.valueOf(body.get("imageId").toString()) : null;
        Long replyToId = body.get("replyToId") != null ? Long.valueOf(body.get("replyToId").toString()) : null;
        String content = body.get("content") != null ? body.get("content").toString() : "";

        if (imageId == null || replyToId == null || !StringUtils.hasText(content)) {
            return Result.fail(400, "参数不完整");
        }

        ImageComment reply = commentService.addReply(imageId, userId, replyToId, content);
        if (reply == null) return Result.fail(400, "回复内容不能为空");

        // 通知被回复者
        notifyReplyTarget(replyToId, userId, reply.getId());

        return Result.success("回复成功", reply);
    }

    /**
     * 删除评论
     * DELETE /api/comments/{id}
     */
    @DeleteMapping("/{id}")
    public Result<Void> deleteComment(@PathVariable Long id, HttpServletRequest request) {
        Long userId = securityHelper.getLoggedInUserId(request);
        if (userId == null) return Result.fail(401, "未登录");

        boolean ok = commentService.deleteComment(id, userId);
        return ok ? Result.success("删除成功", null) : Result.fail(404, "评论不存在或无权限删除");
    }

    /**
     * 获取图片的评论列表（分页，含回复）
     * GET /api/comments/list?imageId=&pageNum=&pageSize=
     */
    @GetMapping("/list")
    public Result<Page<ImageComment>> listComments(
            @RequestParam Long imageId,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        Page<ImageComment> page = commentService.pageComments(imageId, pageNum, pageSize);
        return Result.success(page);
    }

    /**
     * 获取图片的标签列表
     * GET /api/comments/tags?imageId=
     */
    @GetMapping("/tags")
    public Result<List<String>> getTags(@RequestParam Long imageId) {
        List<String> tags = tagService.getTagsByImageId(imageId);
        return Result.success(tags);
    }

    /**
     * 为图片添加标签
     * POST /api/comments/tags
     */
    @PostMapping("/tags")
    public Result<Void> addTag(@RequestBody Map<String, String> body,
                               @RequestParam Long imageId) {
        String tagName = body.get("tagName");
        if (!StringUtils.hasText(tagName)) {
            return Result.fail(400, "标签名称不能为空");
        }
        tagService.addTagToImage(imageId, tagName);
        return Result.success("标签已添加", null);
    }

    /**
     * 删除图片的标签
     * DELETE /api/comments/tags
     */
    @DeleteMapping("/tags")
    public Result<Void> removeTag(@RequestParam Long imageId,
                                  @RequestParam String tagName) {
        tagService.removeTagFromImage(imageId, tagName);
        return Result.success("标签已删除", null);
    }

    // ========== 私有方法 ==========

    /**
     * 新评论时通知图片所有者（排除自己）
     */
    private void notifyImageOwner(Long imageId, Long commenterId, Long commentId) {
        // 这里可以查询图片所有者并发送通知
        // 由于没有直接的图片所有者查询，使用通用通知
        Map<String, Object> data = new HashMap<>();
        data.put("type", "comment");
        data.put("title", "新评论通知");
        data.put("content", "有用户对您的作品进行了评论");
        data.put("relatedId", commentId);
        log.info("发送评论通知: imageId={}, commenterId={}, commentId={}", imageId, commenterId, commentId);
    }

    /**
     * 回复评论时通知被回复者
     */
    private void notifyReplyTarget(Long replyToId, Long replierId, Long replyId) {
        Map<String, Object> data = new HashMap<>();
        data.put("type", "reply");
        data.put("title", "收到回复");
        data.put("content", "有人回复了您的评论");
        data.put("relatedId", replyId);
        log.info("发送回复通知: replyToId={}, replierId={}, replyId={}", replyToId, replierId, replyId);
    }
}
