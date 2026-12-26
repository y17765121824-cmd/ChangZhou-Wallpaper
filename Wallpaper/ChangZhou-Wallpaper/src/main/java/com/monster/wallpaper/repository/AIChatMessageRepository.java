package com.monster.wallpaper.repository;

import com.monster.wallpaper.entity.AIChatMessage;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.List;

/**
 * AI聊天消息仓库接口，继承自MongoRepository
 * 提供对AI聊天消息数据的访问和操作方法
 */
public interface AIChatMessageRepository extends MongoRepository<AIChatMessage, String> {
    /**
     * 根据会话ID查询聊天消息，并按创建时间升序排列
     * @param sessionId 会话ID
     * @return 返回指定会话ID的所有聊天消息列表，按创建时间升序排列
     */
    List<AIChatMessage> findBySessionIdOrderByCreateTimeAsc(String sessionId);
    /**
     * 根据用户ID查询聊天消息，并按创建时间升序排列
     * @param userId 用户ID
     * @return 返回指定用户ID的所有聊天消息列表，按创建时间升序排列
     */
    List<AIChatMessage> findByUserIdOrderByCreateTimeAsc(Long userId);
    /**
     * 统计指定会话ID的聊天消息数量
     * @param sessionId 会话ID
     * @return 返回指定会话ID的聊天消息总数
     */
    long countBySessionId(String sessionId);
    /**
     * 删除指定会话ID的所有聊天消息
     * @param sessionId 会话ID
     * @return 返回被删除的聊天消息数量
     */
    long deleteBySessionId(String sessionId);
}
