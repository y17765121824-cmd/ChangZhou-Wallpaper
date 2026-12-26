package com.monster.wallpaper.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.LocalDateTime;
import java.util.List;

/**
 * AI 对话会话
 */
@Data
@Document(collection = "ai_chat_sessions")
public class AIChatSession {

    @Id
    private String id;

    /** 用户 ID */
    private Long userId;

    /** 模型 */
    private String model;

    /** 图片分类 */
    private String imageCategory;

    /** Nano Banana 2 参数 */
    private String aspectRatio;
    private String imageSize;

    /** GPT Image 2 参数 */
    private String size;
    private String quality;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 消息总数 */
    private Integer messageCount;

    /** 最后一条消息预览 */
    private String lastMessagePreview;
}
