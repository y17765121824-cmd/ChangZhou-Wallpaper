package com.monster.wallpaper.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.monster.wallpaper.entity.Notification;

/**
 * 通知服务接口
 */
public interface NotificationService {

    /**
     * 创建通知
     */
    void createNotification(Long userId, String type, String title, String content, Long relatedId);

    /**
     * 查询用户未读通知数量
     */
    long countUnread(Long userId);

    /**
     * 分页查询用户通知列表
     */
    Page<Notification> pageNotifications(Long userId, int pageNum, int pageSize);

    /**
     * 标记为已读
     */
    void markAsRead(Long notificationId, Long userId);

    /**
     * 全部标记为已读
     */
    void markAllAsRead(Long userId);
}
