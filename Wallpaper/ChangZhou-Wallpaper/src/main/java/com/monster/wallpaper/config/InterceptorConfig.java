package com.monster.wallpaper.config;

import com.monster.wallpaper.interceptor.JwtInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 拦截器配置：对上传/下载/更新/删除、点赞、用户中心接口做登录校验
 */
@Configuration
@RequiredArgsConstructor
public class InterceptorConfig implements WebMvcConfigurer {

    private final JwtInterceptor jwtInterceptor;

/**
 * 添加拦截器配置
 * 该方法用于配置需要JWT验证的API路径
 * @param registry 拦截器注册器，用于添加和配置拦截器
 */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
    // 添加JWT拦截器，并指定需要拦截的API路径
        registry.addInterceptor(jwtInterceptor)
            // 添加需要拦截的路径模式，这些路径需要JWT验证
                .addPathPatterns(
                        "/api/images/upload",
                        "/api/images/download/**",
                        "/api/images/update",
                        "/api/images/delete/**",
                        "/api/images/like/**",
                        "/api/images/unlike/**",
                        "/api/images/toggle-like/**",
                        "/api/images/my-likes",
                        "/api/images/my-favorites",
                        "/api/images/my-downloads",
                        "/api/images/my-works",
                        "/api/images/save-to-library",
                        "/api/auth/me",
                        "/api/auth/profile",
                        "/api/auth/password",
                        "/api/auth/unlock-vip",
                        "/api/auth/recharge",
                        "/api/comments/**",
                        "/api/notifications/**",
                        "/api/chat/**"
                )
                // 排除：生成任务查询接口无需登录
                .excludePathPatterns("/api/images/generate/task/**", "/api/images/generate");
    }
}
