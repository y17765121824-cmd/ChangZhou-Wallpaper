package com.monster.wallpaper.controller;

import com.monster.wallpaper.common.Result;
import com.monster.wallpaper.entity.AIChatMessage;
import com.monster.wallpaper.entity.AIChatSession;
import com.monster.wallpaper.service.AIChatService;
import com.monster.wallpaper.service.SecurityHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final AIChatService chatService;
    private final SecurityHelper securityHelper;

    /** 创建新对话 */
    @PostMapping("/sessions")
    public Result<Map<String, Object>> createSession(@RequestBody Map<String, String> body,
                                                      HttpServletRequest request) {
        Long userId = securityHelper.getLoggedInUserId(request);
        if (userId == null) return Result.fail(401, "未登录");

        String model = body.getOrDefault("model", "gpt-image-2");
        String imageCategory = body.getOrDefault("imageCategory", "wallpaper");

        AIChatSession session = chatService.createSession(userId, model, imageCategory);

        Map<String, Object> data = new HashMap<>();
        data.put("sessionId", session.getId());
        data.put("model", session.getModel());
        data.put("imageCategory", session.getImageCategory());
        data.put("messageCount", session.getMessageCount());
        data.put("createTime", session.getCreateTime());
        return Result.success(data);
    }

    /** 保存消息（user 发送 或 ai 回复） */
    @PostMapping("/sessions/{sessionId}/messages")
    public Result<AIChatMessage> saveMessage(@PathVariable String sessionId,
                                              @RequestBody Map<String, String> body,
                                              HttpServletRequest request) {
        Long userId = securityHelper.getLoggedInUserId(request);
        if (userId == null) return Result.fail(401, "未登录");

        String role = body.get("role");
        String content = body.getOrDefault("content", "");
        String imageInfoJson = body.get("imageInfoJson");
        String error = body.get("error");
        String imagesJson = body.get("imagesJson");

        AIChatMessage msg = chatService.saveMessage(userId, sessionId, role, content,
                imageInfoJson, error, imagesJson);
        return Result.success(msg);
    }

    /** 获取会话消息 */
    @GetMapping("/sessions/{sessionId}/messages")
    public Result<List<AIChatMessage>> getMessages(@PathVariable String sessionId,
                                                    HttpServletRequest request) {
        Long userId = securityHelper.getLoggedInUserId(request);
        if (userId == null) return Result.fail(401, "未登录");

        List<AIChatMessage> messages = chatService.getMessages(sessionId);
        // 权限校验：只返回当前用户的消息
        return Result.success(messages.stream()
                .filter(m -> userId.equals(m.getUserId()))
                .toList());
    }

    /** 获取用户会话列表 */
    @GetMapping("/sessions")
    public Result<List<AIChatSession>> getSessions(HttpServletRequest request) {
        Long userId = securityHelper.getLoggedInUserId(request);
        if (userId == null) return Result.fail(401, "未登录");

        return Result.success(chatService.getSessions(userId));
    }

    /** 删除会话 */
    @DeleteMapping("/sessions/{sessionId}")
    public Result<Void> deleteSession(@PathVariable String sessionId,
                                       HttpServletRequest request) {
        Long userId = securityHelper.getLoggedInUserId(request);
        if (userId == null) return Result.fail(401, "未登录");

        boolean ok = chatService.deleteSession(sessionId, userId);
        return ok ? Result.success() : Result.fail(404, "会话不存在");
    }

    /** 删除用户所有对话 */
    @DeleteMapping("/sessions")
    public Result<Void> deleteAllSessions(HttpServletRequest request) {
        Long userId = securityHelper.getLoggedInUserId(request);
        if (userId == null) return Result.fail(401, "未登录");

        chatService.deleteAllSessions(userId);
        return Result.success();
    }

    /**
     * 更新消息的 imageInfo（存入分类后同步更新）
     * PUT /api/chat/messages/{messageId}/image-info
     */
    @PutMapping("/messages/{messageId}/image-info")
    public Result<Void> updateMessageImageInfo(@PathVariable String messageId,
                                                @RequestBody Map<String, String> body,
                                                HttpServletRequest request) {
        Long userId = securityHelper.getLoggedInUserId(request);
        if (userId == null) return Result.fail(401, "未登录");

        String imageInfoJson = body.get("imageInfoJson");
        chatService.updateMessageImageInfo(messageId, imageInfoJson);
        return Result.success("更新成功", null);
    }
}
