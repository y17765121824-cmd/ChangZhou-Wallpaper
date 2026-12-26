package com.monster.wallpaper.service;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * AI 异步生成任务服务
 * 将耗时的 AI 图片/视频生成改为异步执行，避免阻塞 HTTP 线程
 */
@Slf4j
@Service
public class AsyncGenerateService {

    /** 任务状态存储：taskId -> 任务信息 */
    private final Map<String, TaskInfo> taskStore = new ConcurrentHashMap<>();

    /**
     * 异步执行 AI 生成任务
     *
     * @param taskId         任务 ID（调用方传入）
     * @param userId         用户 ID
     * @param generateLogic  实际的生成逻辑（Supplier，返回生成的 ImageInfo）
     */
    @Async("taskExecutor")
    public void executeAsync(String taskId, Long userId, Supplier<Object> generateLogic) {
        taskStore.put(taskId, new TaskInfo(taskId, userId, TaskStatus.RUNNING, null, null));
        log.info("异步生成任务开始，taskId={}, userId={}", taskId, userId);
        try {
            Object result = generateLogic.get();
            taskStore.put(taskId, new TaskInfo(taskId, userId, TaskStatus.COMPLETED, null, result));
            log.info("异步生成任务完成，taskId={}", taskId);
        } catch (Exception e) {
            log.error("异步生成任务失败，taskId={}", taskId, e);
            taskStore.put(taskId, new TaskInfo(taskId, userId, TaskStatus.FAILED, e.getMessage(), null));
        }
    }

    /**
     * 查询任务状态
     */
    public TaskInfo getTaskStatus(String taskId) {
        return taskStore.get(taskId);
    }

    /**
     * 取消任务（仅 RUNNING 状态可取消）
     */
    public boolean cancelTask(String taskId) {
        TaskInfo info = taskStore.get(taskId);
        if (info == null || info.getStatus() != TaskStatus.RUNNING) {
            return false;
        }
        // 注意：这里仅标记取消，实际中断需要任务支持
        taskStore.put(taskId, new TaskInfo(taskId, info.getUserId(), TaskStatus.CANCELLED, "用户取消", null));
        return true;
    }

    public enum TaskStatus {
        RUNNING, COMPLETED, FAILED, CANCELLED
    }

    @Data
    @AllArgsConstructor
    public static class TaskInfo {
        private final String taskId;
        private final Long userId;
        private final TaskStatus status;
        private final String errorMessage;
        /** 生成完成后的结果（ImageInfo）；未完成后为 null */
        private final Object result;
    }
}
