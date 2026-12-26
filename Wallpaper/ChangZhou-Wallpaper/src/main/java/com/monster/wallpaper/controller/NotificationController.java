package com.monster.wallpaper.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.monster.wallpaper.common.Result;
import com.monster.wallpaper.entity.Notification;
import com.monster.wallpaper.service.NotificationService;
import com.monster.wallpaper.service.SecurityHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;

/**
 * 通知控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final SecurityHelper securityHelper;

    /**
     * 获取未读通知数量
     * GET /api/notifications/unread-count
     */
    @GetMapping("/unread-count")
    public Result<Map<String, Object>> unreadCount(HttpServletRequest request) {
        Long userId = securityHelper.getLoggedInUserId(request);
        if (userId == null) return Result.fail(401, "未登录");

        long count = notificationService.countUnread(userId);
        Map<String, Object> data = Map.of("unreadCount", count);
        return Result.success(data);
    }

    /**
     * 获取通知列表（分页）
     * GET /api/notifications/list?pageNum=&pageSize=
     */
    @GetMapping("/list")
    public Result<Page<Notification>> list(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            HttpServletRequest request) {
        Long userId = securityHelper.getLoggedInUserId(request);
        if (userId == null) return Result.fail(401, "未登录");

        Page<Notification> page = notificationService.pageNotifications(userId, pageNum, pageSize);
        return Result.success(page);
    }

    /**
     * 标记单个通知为已读
     * PUT /api/notifications/read/{id}
     */
    @PutMapping("/read/{id}")
    public Result<Void> markAsRead(@PathVariable Long id, HttpServletRequest request) {
        Long userId = securityHelper.getLoggedInUserId(request);
        if (userId == null) return Result.fail(401, "未登录");

        notificationService.markAsRead(id, userId);
        return Result.success("已标记为已读", null);
    }

    /**
     * 全部标记为已读
     * PUT /api/notifications/read-all
     */
    @PutMapping("/read-all")
    public Result<Void> markAllAsRead(HttpServletRequest request) {
        Long userId = securityHelper.getLoggedInUserId(request);
        if (userId == null) return Result.fail(401, "未登录");

        notificationService.markAllAsRead(userId);
        return Result.success("已全部标记为已读", null);
    }

    /**
     * 创建测试通知（调试用）
     * POST /api/notifications/test
     */
    @PostMapping("/test")
    public Result<Void> testNotification(@RequestBody Map<String, Object> body,
                                         HttpServletRequest request) {
        Long userId = securityHelper.getLoggedInUserId(request);
        if (userId == null) return Result.fail(401, "未登录");

        String type = body.get("type") != null ? body.get("type").toString() : "system";
        String title = body.get("title") != null ? body.get("title").toString() : "测试通知";
        String content = body.get("content") != null ? body.get("content").toString() : "这是一条测试通知";

        notificationService.createNotification(userId, type, title, content, null);
        return Result.success("通知已创建", null);
    }
}
