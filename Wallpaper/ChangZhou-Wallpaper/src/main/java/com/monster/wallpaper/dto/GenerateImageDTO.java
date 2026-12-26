package com.monster.wallpaper.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import java.util.List;
import java.util.Map;

/**
 * AI 图片生成请求
 */
@Data
public class GenerateImageDTO {

    @NotBlank(message = "描述词不能为空")
    private String prompt;

    @NotBlank(message = "分类不能为空")
    private String imageCategory;

    /** 模型 */
    private String model;

    // ── GPT Image 2 参数 ──
    /** 尺寸：auto / 1024x1024 / 1920x1088 等 */
    private String size;
    /** 质量：auto / high / medium / low */
    private String quality;

    // ── Nano Banana 2 参数 ──
    /** 图片比例：1:1 / 16:9 / 9:16 等 */
    private String aspectRatio;
    /** 分辨率：1K / 2K / 4K */
    private String imageSize;

    // ── Grok Video 3 参数 ──
    /** 视频时长：6 / 10（秒） */
    private String videoDuration;

    // ── Agnes Video 2.5 参数 ──
    /** 生成模式：text / keyframe / reference */
    private String mode;
    /** 首帧图片 URL */
    private String firstFrame;
    /** 尾帧图片 URL */
    private String lastFrame;
    /** 参考图片 URL 列表（reference 模式） */
    private List<String> agnesImages;
    /** 参考音频 URL 列表（reference 模式） */
    private List<String> audios;
    /** 参考视频对象列表（reference 模式） */
    private List<Map<String, Object>> videos;

    // ── 通用 ──
    /** 参考图片（URL 或 data:image/...;base64,...） */
    private List<String> images;
    /** 自定义名称 */
    private String imageName;

    /** 负面提示词（告诉AI不要生成什么） */
    private String negativePrompt;
}
