package com.monster.wallpaper.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * VIP 套餐枚举
 * 4 档套餐，权益：图片无限下载 + 视频分类解锁（视频下载有每日次数限制）
 */
@Getter
@AllArgsConstructor
public enum VipPlan {

    /** 黄金月卡：30天，38元，视频每日10次 */
    GOLD(1, "黄金VIP月卡", "黄金VIP", 30, new BigDecimal("38.00"), 10, "月卡"),
    /** 铂金季卡：90天，108元，视频每日15次 */
    PLATINUM(2, "铂金VIP季卡", "铂金VIP", 90, new BigDecimal("108.00"), 15, "季卡"),
    /** 钻石年卡：365天，168元，视频每日20次 */
    DIAMOND(3, "钻石VIP年卡", "钻石VIP", 365, new BigDecimal("168.00"), 20, "年卡"),
    /** 至尊永久：永久，288元，视频下载无限制 */
    SUPREME(4, "至尊永久VIP", "至尊VIP", -1, new BigDecimal("288.00"), -1, "永久");

    /** 套餐等级编码 */
    private final int level;
    /** 套餐完整名称 */
    private final String name;
    /** 套餐简称 */
    private final String shortName;
    /** 有效天数（-1 表示永久） */
    private final int durationDays;
    /** 价格（元） */
    private final BigDecimal price;
    /** 视频每日下载次数上限（-1 表示无限制） */
    private final int dailyVideoLimit;
    /** 周期标签 */
    private final String periodLabel;

    /**
     * 根据等级编码获取套餐
     */
    public static VipPlan ofLevel(Integer level) {
        if (level == null || level <= 0) {
            return null;
        }
        return Arrays.stream(values())
                .filter(p -> p.level == level)
                .findFirst()
                .orElse(null);
    }

    /**
     * 计算开通后的到期时间
     *
     * @param baseTime 基准时间（通常为当前时间，或在原到期时间上续期）
     * @return 到期时间；永久套餐返回 null
     */
    public LocalDateTime calcExpireTime(LocalDateTime baseTime) {
        if (durationDays < 0) {
            return null; // 永久
        }
        return baseTime.plusDays(durationDays);
    }

    /**
     * 是否无限制下载
     */
    public boolean isUnlimited() {
        return dailyVideoLimit < 0;
    }

    /**
     * 转为前端展示用的信息 Map
     */
    public java.util.Map<String, Object> toInfoMap() {
        java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("level", level);
        m.put("name", name);
        m.put("shortName", shortName);
        m.put("price", price);
        m.put("durationDays", durationDays);
        m.put("dailyVideoLimit", dailyVideoLimit);
        m.put("periodLabel", periodLabel);
        m.put("unlimited", isUnlimited());
        return m;
    }

    /**
     * 全部套餐列表（按等级升序）
     */
    public static List<VipPlan> all() {
        return Arrays.stream(values()).collect(Collectors.toList());
    }
}
