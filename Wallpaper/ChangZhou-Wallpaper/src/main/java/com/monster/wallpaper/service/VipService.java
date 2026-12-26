package com.monster.wallpaper.service;

import com.monster.wallpaper.entity.User;
import com.monster.wallpaper.enums.VipPlan;

import java.util.Map;

/**
 * VIP 服务：套餐开通、状态判断、视频下载限额检查与计数
 */
public interface VipService {

    /**
     * 判断用户当前是否为有效 VIP（等级 > 0 且未过期）
     */
    boolean isActiveVip(User user);

    /**
     * 获取用户当前有效套餐（过期返回 null）
     */
    VipPlan getActivePlan(User user);

    /**
     * 开通套餐（余额支付），返回更新后的用户
     *
     * @param userId 用户ID
     * @param level  套餐等级 1-4
     * @return 更新后的用户实体
     */
    User unlockVip(Long userId, int level);

    /**
     * 检查并尝试消耗一次视频下载配额
     * 至尊永久 / 当日次数未达上限时通过，否则拒绝
     *
     * @param user 用户（需已校验为 VIP）
     * @return true=允许下载；false=已达当日上限
     */
    boolean tryConsumeVideoQuota(User user);

    /**
     * 获取今日已下载视频次数（处理跨天重置）
     */
    int getTodayVideoDownloadCount(User user);

    /**
     * 获取今日剩余视频下载次数（-1 表示无限制）
     */
    int getTodayRemainingQuota(User user);

    /**
     * 构建 VIP 状态信息（用于 /vip-info、/me 接口返回）
     */
    Map<String, Object> buildVipStatus(User user);
}
