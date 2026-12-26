package com.monster.wallpaper.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * GPT Image 2 异步任务响应（创建任务 & 查询状态共用）
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class DallEResponseDTO {

    /** 任务 ID（用于轮询） */
    @JsonProperty("task_id")
    private Long taskId;

    /** 终态判定：pending / running / success / failed */
    private String state;

    /** 是否已到达终态 */
    @JsonProperty("is_final")
    private Boolean isFinal;

    /** 进度百分比（如 "45%"） */
    private String progress;

    /** 中文展示状态（如 "处理中"、"已完成"） */
    private String status;

    /** 成功时：结果图片的公网 URL */
    @JsonProperty("result_url")
    private String resultUrl;

    /** 结果类型 */
    @JsonProperty("result_type")
    private String resultType;

    /** 失败时的错误信息 */
    private String error;

    /** 消耗 */
    private Integer cost;
}
