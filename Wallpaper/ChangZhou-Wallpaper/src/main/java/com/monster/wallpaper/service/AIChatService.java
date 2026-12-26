package com.monster.wallpaper.service;

import com.monster.wallpaper.entity.AIChatMessage;
import com.monster.wallpaper.entity.AIChatSession;
import com.monster.wallpaper.repository.AIChatMessageRepository;
import com.monster.wallpaper.repository.AIChatSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * AI 对话服务 — MongoDB 存储
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AIChatService {

    private final AIChatSessionRepository sessionRepo;
    private final AIChatMessageRepository messageRepo;
    private final MongoTemplate mongoTemplate;

    /** 创建新会话并返回 sessionId */
    public AIChatSession createSession(Long userId, String model, String imageCategory) {
        AIChatSession session = new AIChatSession();
        session.setId(UUID.randomUUID().toString());
        session.setUserId(userId);
        session.setModel(model);
        session.setImageCategory(imageCategory);
        session.setCreateTime(LocalDateTime.now());
        session.setUpdateTime(LocalDateTime.now());
        session.setMessageCount(0);
        sessionRepo.insert(session);
        log.info("创建 AI 对话会话，sessionId={}, userId={}, model={}", session.getId(), userId, model);
        return session;
    }

    /** 保存一条消息，返回消息对象（含 id） */
    public AIChatMessage saveMessage(Long userId, String sessionId,
                                      String role, String content,
                                      String imageInfoJson, String error,
                                      String imagesJson) {
        AIChatMessage msg = new AIChatMessage();
        msg.setSessionId(sessionId);
        msg.setUserId(userId);
        msg.setRole(role);
        msg.setContent(content);
        msg.setImageInfoJson(imageInfoJson);
        msg.setError(error);
        msg.setImagesJson(imagesJson);
        msg.setCreateTime(LocalDateTime.now());
        messageRepo.insert(msg);

        // 更新会话信息
        int count = (int) messageRepo.countBySessionId(sessionId) + 1;
        sessionRepo.findById(sessionId).ifPresent(s -> {
            s.setMessageCount(count);
            s.setUpdateTime(LocalDateTime.now());
            if (StringUtils.hasText(content) && content.length() > 50) {
                s.setLastMessagePreview(content.substring(0, 50) + "...");
            } else {
                s.setLastMessagePreview(content);
            }
            sessionRepo.save(s);
        });

        return msg;
    }

    /** 获取会话的全部消息（按时间正序） */
    public List<AIChatMessage> getMessages(String sessionId) {
        return messageRepo.findBySessionIdOrderByCreateTimeAsc(sessionId);
    }

    /** 获取用户所有会话（按更新时间倒序） */
    public List<AIChatSession> getSessions(Long userId) {
        return sessionRepo.findByUserIdOrderByUpdateTimeDesc(userId);
    }

    /** 删除整个会话（含所有消息） */
    public boolean deleteSession(String sessionId, Long userId) {
        boolean deleted = sessionRepo.deleteByIdAndUserId(sessionId, userId) > 0;
        messageRepo.deleteBySessionId(sessionId);
        return deleted;
    }

    /** 删除用户所有会话（含所有消息） */
    public void deleteAllSessions(Long userId) {
        List<AIChatSession> sessions = sessionRepo.findByUserIdOrderByUpdateTimeDesc(userId);
        for (AIChatSession s : sessions) {
            messageRepo.deleteBySessionId(s.getId());
        }
        sessionRepo.deleteByUserId(userId);
    }

    /** 更新消息的 imageInfoJson */
    public void updateMessageImageInfo(String messageId, String imageInfoJson) {
        Query query = new Query(Criteria.where("_id").is(messageId));
        Update update = new Update().set("imageInfoJson", imageInfoJson);
        mongoTemplate.updateFirst(query, update, AIChatMessage.class);
    }
}
