package com.monster.wallpaper.service;

import com.monster.wallpaper.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 安全上下文工具：从请求中提取当前用户信息
 */
@Component
@RequiredArgsConstructor
public class SecurityHelper {

    private final JwtUtil jwtUtil;

    /**
     * 尝试从 Authorization 请求头中解析用户 ID
     * 未登录或 token 无效时返回 null（不抛异常）
     */
    public Long getLoggedInUserId(HttpServletRequest request) {
        try {
            String authHeader = request.getHeader("Authorization");
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                return null;
            }
            String token = authHeader.substring(7);
            if (!jwtUtil.isValid(token)) {
                return null;
            }
            return jwtUtil.getUserId(token);
        } catch (Exception e) {
            return null;
        }
    }
}
