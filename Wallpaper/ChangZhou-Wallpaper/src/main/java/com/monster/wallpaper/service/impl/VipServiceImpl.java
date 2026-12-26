package com.monster.wallpaper.service.impl;

import com.monster.wallpaper.entity.User;
import com.monster.wallpaper.enums.VipPlan;
import com.monster.wallpaper.mapper.UserMapper;
import com.monster.wallpaper.service.VipService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * VIP 服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VipServiceImpl implements VipService {

    private final UserMapper userMapper;

    @Override
    public boolean isActiveVip(User user) {
        return getActivePlan(user) != null;
    }

    @Override
    public VipPlan getActivePlan(User user) {
        if (user == null || user.getVipLevel() == null || user.getVipLevel() <= 0) {
            return null;
        }
        VipPlan plan = VipPlan.ofLevel(user.getVipLevel());
        if (plan == null) {
            return null;
        }
        // 永久套餐（至尊）无需检查过期
        if (plan.getDurationDays() < 0) {
            return plan;
        }
        // 期限套餐：检查是否过期
        if (user.getVipExpireTime() == null) {
            return null;
        }
        if (user.getVipExpireTime().isBefore(LocalDateTime.now())) {
            return null; // 已过期
        }
        return plan;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public User unlockVip(Long userId, int level) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        VipPlan plan = VipPlan.ofLevel(level);
        if (plan == null) {
            throw new IllegalArgumentException("无效的套餐等级：" + level);
        }
        // 已是该套餐且未过期则提示
        VipPlan current = getActivePlan(user);
        if (current != null && current.getLevel() == level) {
            throw new IllegalStateException("当前套餐仍在有效期内，无需重复开通");
        }

        // 余额校验
        BigDecimal balance = user.getBalance() == null ? BigDecimal.ZERO : user.getBalance();
        if (balance.compareTo(plan.getPrice()) < 0) {
            throw new IllegalArgumentException("余额不足，当前余额 " + balance + " 元，需支付 " + plan.getPrice() + " 元");
        }

        // 计算到期时间：在当前有效期的剩余基础上续期（若升级则从现在起算）
        // 简化策略：新开通/升级按当前时间起算；同档续期在原到期时间上累加
        LocalDateTime baseTime = LocalDateTime.now();
        if (current != null && current.getLevel() == level && user.getVipExpireTime() != null
                && user.getVipExpireTime().isAfter(baseTime)) {
            baseTime = user.getVipExpireTime();
        }
        LocalDateTime expireTime = plan.calcExpireTime(baseTime);

        // 扣款 + 更新套餐
        BigDecimal newBalance = balance.subtract(plan.getPrice());
        User update = new User();
        update.setId(userId);
        update.setBalance(newBalance);
        update.setVipLevel(level);
        update.setVipExpireTime(expireTime);
        // 切换套餐时重置当日下载计数
        if (current == null || current.getLevel() != level) {
            update.setVideoDownloadCount(0);
            update.setVideoDownloadDate(LocalDate.now());
        }
        userMapper.updateById(update);

        log.info("用户 {} 开通 {}，扣款 {} 元，到期 {}，剩余余额 {}",
                userId, plan.getName(), plan.getPrice(), expireTime, newBalance);

        return userMapper.selectById(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean tryConsumeVideoQuota(User user) {
        if (user == null) return false;
        VipPlan plan = getActivePlan(user);
        if (plan == null) return false;
        // 至尊永久无限制
        if (plan.isUnlimited()) return true;

        int used = getTodayVideoDownloadCount(user);
        if (used >= plan.getDailyVideoLimit()) {
            return false;
        }
        // 原子性 SQL 更新，防止并发超额
        int updated = userMapper.incrementVideoDownloadCount(user.getId(), LocalDate.now());
        if (updated > 0) {
            user.setVideoDownloadCount(used + 1);
            user.setVideoDownloadDate(LocalDate.now());
        }
        return updated > 0;
    }

    @Override
    public int getTodayVideoDownloadCount(User user) {
        if (user == null) return 0;
        LocalDate today = LocalDate.now();
        if (user.getVideoDownloadDate() == null || !user.getVideoDownloadDate().equals(today)) {
            return 0; // 跨天重置
        }
        return user.getVideoDownloadCount() == null ? 0 : user.getVideoDownloadCount();
    }

    @Override
    public int getTodayRemainingQuota(User user) {
        VipPlan plan = getActivePlan(user);
        if (plan == null) return 0;
        if (plan.isUnlimited()) return -1; // 无限制
        int used = getTodayVideoDownloadCount(user);
        return Math.max(0, plan.getDailyVideoLimit() - used);
    }

    @Override
    public Map<String, Object> buildVipStatus(User user) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (user == null) {
            m.put("vipLevel", 0);
            m.put("isActive", false);
            m.put("planName", null);
            m.put("shortName", null);
            m.put("expireTime", null);
            m.put("permanent", false);
            m.put("todayVideoDownloadCount", 0);
            m.put("todayRemainingQuota", 0);
            m.put("dailyVideoLimit", 0);
            return m;
        }
        VipPlan plan = getActivePlan(user);
        boolean active = plan != null;
        m.put("vipLevel", user.getVipLevel() == null ? 0 : user.getVipLevel());
        m.put("isActive", active);
        m.put("planName", plan != null ? plan.getName() : null);
        m.put("shortName", plan != null ? plan.getShortName() : null);
        m.put("expireTime", user.getVipExpireTime());
        m.put("permanent", plan != null && plan.getDurationDays() < 0);
        m.put("todayVideoDownloadCount", getTodayVideoDownloadCount(user));
        m.put("todayRemainingQuota", getTodayRemainingQuota(user));
        m.put("dailyVideoLimit", plan != null ? plan.getDailyVideoLimit() : 0);
        return m;
    }
}
