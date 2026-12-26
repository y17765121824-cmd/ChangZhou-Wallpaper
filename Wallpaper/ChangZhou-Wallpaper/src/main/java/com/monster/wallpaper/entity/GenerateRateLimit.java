package com.monster.wallpaper.entity;

import lombok.Data;

/**
 * AI 生成频率限制记录（内存）
 */
@Data
public class GenerateRateLimit {
    private Long userId;
    private long lastGenerateTime; // 上次生成时间（毫秒）
    private int count;             // 当前窗口内生成次数

    public GenerateRateLimit(Long userId) {
        this.userId = userId;
        this.lastGenerateTime = System.currentTimeMillis();
        this.count = 1;
    }
}
