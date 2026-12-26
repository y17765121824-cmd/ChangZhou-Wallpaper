package com.monster.wallpaper.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.LocalDateTime;

/**
 * AI 对话消息
 */
@Data
@Document(collection = "ai_chat_messages")
public class AIChatMessage {

    @Id
    private String id;

    /** 所属会话 ID */
    private String sessionId;

    /** 用户 ID */
    private Long userId;

    /** 角色: user / ai */
    private String role;

    /** 消息文本内容 */
    private String content;

    /** 生成的图片信息（生成成功时） */
    private String imageInfoJson;

    /** 错误信息 */
    private String error;

    /** 参考图数据（最多14张，base64 前100字符，完整数据存原始JSON） */
    private String imagesJson;

    /** 创建时间 */
    private LocalDateTime createTime;
}
