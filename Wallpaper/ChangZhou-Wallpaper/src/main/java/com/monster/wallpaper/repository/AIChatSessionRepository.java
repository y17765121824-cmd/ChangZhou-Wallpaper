package com.monster.wallpaper.repository;

import com.monster.wallpaper.entity.AIChatSession;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.List;

public interface AIChatSessionRepository extends MongoRepository<AIChatSession, String> {
/**
 * 根据用户ID查询聊天会话列表，并按更新时间降序排列
 *
 * @param userId 用户ID，用于查询该用户的所有聊天会话
 * @return 返回一个按更新时间降序排列的AI聊天会话列表
 */
    List<AIChatSession> findByUserIdOrderByUpdateTimeDesc(Long userId);
    long deleteByUserId(Long userId);
    long deleteByIdAndUserId(String id, Long userId);
}
