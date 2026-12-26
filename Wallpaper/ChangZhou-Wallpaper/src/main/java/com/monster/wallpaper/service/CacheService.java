package com.monster.wallpaper.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * Redis 缓存服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CacheService {

    private final RedisTemplate<String, Object> redisTemplate;

    // ========== 缓存 key 常量 ==========
    public static final String IMG_DETAIL_KEY = "img:detail:";      // img:detail:{id}
    public static final String IMG_LIST_KEY = "img:list:";           // img:list:{category}:{sort}:{keyword}:{pageNum}:{pageSize}
    public static final String USER_INFO_KEY = "usr:info:";          // usr:info:{userId}
    public static final String LIKE_COUNT_KEY = "img:likes:";        // img:likes:{id}
    public static final String VIEW_COUNT_KEY = "img:views:";        // img:views:{id}
    public static final long DEFAULT_TTL_MINUTES = 5;

    /**
     * 获取图片详情缓存
     */
    public Object getDetail(Long imageId) {
        return redisTemplate.opsForValue().get(IMG_DETAIL_KEY + imageId);
    }

    /**
     * 设置图片详情缓存
     */
    public void setDetail(Long imageId, Object value) {
        redisTemplate.opsForValue().set(IMG_DETAIL_KEY + imageId, value, Duration.ofMinutes(DEFAULT_TTL_MINUTES));
    }

    /**
     * 删除图片详情缓存（更新/删除时调用）
     */
    public void delDetail(Long imageId) {
        redisTemplate.delete(IMG_DETAIL_KEY + imageId);
    }

    /**
     * 获取列表缓存
     */
    public Object getList(String category, String sort, String keyword, int pageNum, int pageSize) {
        String key = IMG_LIST_KEY + category + ":" + sort + ":" + keyword + ":" + pageNum + ":" + pageSize;
        return redisTemplate.opsForValue().get(key);
    }

    /**
     * 设置列表缓存
     */
    public void setList(String category, String sort, String keyword, int pageNum, int pageSize, Object value) {
        String key = IMG_LIST_KEY + category + ":" + sort + ":" + keyword + ":" + pageNum + ":" + pageSize;
        redisTemplate.opsForValue().set(key, value, Duration.ofMinutes(DEFAULT_TTL_MINUTES));
    }

    /**
     * 删除列表缓存（当图片更新/删除/新增时调用）
     */
    public void invalidateList() {
        // 删除所有图片列表缓存
        String pattern = IMG_LIST_KEY + "*";
        redisTemplate.keys(pattern).forEach(redisTemplate::delete);
        log.info("已清除所有图片列表缓存");
    }

    /**
     * 获取用户信息缓存
     */
    public Object getUserInfo(Long userId) {
        return redisTemplate.opsForValue().get(USER_INFO_KEY + userId);
    }

    /**
     * 设置用户信息缓存
     */
    public void setUserInfo(Long userId, Object value) {
        redisTemplate.opsForValue().set(USER_INFO_KEY + userId, value, Duration.ofMinutes(DEFAULT_TTL_MINUTES));
    }

    /**
     * 删除用户信息缓存
     */
    public void delUserInfo(Long userId) {
        redisTemplate.delete(USER_INFO_KEY + userId);
    }

    /**
     * 点赞数自增（用于实时更新）
     */
    public Long incrLike(Long imageId) {
        return redisTemplate.opsForValue().increment(LIKE_COUNT_KEY + imageId);
    }

    /**
     * 浏览次数自增
     */
    public Long incrView(Long imageId) {
        return redisTemplate.opsForValue().increment(VIEW_COUNT_KEY + imageId);
    }
}
