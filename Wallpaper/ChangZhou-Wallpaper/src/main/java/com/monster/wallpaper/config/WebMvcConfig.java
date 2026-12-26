package com.monster.wallpaper.config;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 静态资源映射：把 uploads 目录暴露给前端访问
 */
@Slf4j
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Value("${file.upload-dir}")
    private String uploadDir;

    private String fileLocation;

    @PostConstruct
    public void init() {
        // 解析绝对路径
        Path absolutePath = Paths.get(uploadDir).toAbsolutePath().normalize();
        // 确保目录存在
        try {
            Files.createDirectories(absolutePath);
        } catch (Exception e) {
            log.warn("创建上传目录失败: {}", absolutePath, e);
        }
        // 使用 toUri().toString() 自动生成正确的 file:/// 格式，Windows 兼容
        this.fileLocation = absolutePath.toUri().toString();
        if (!this.fileLocation.endsWith("/")) {
            this.fileLocation += "/";
        }
        log.info("静态资源映射: {} -> {}", "/avatar/**, /wallpaper/**, /4k/**, /anime/**", this.fileLocation);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String[] patterns = {"/upload/**", "/avatar/**", "/wallpaper/**", "/4k/**",
                "/anime/**", "/video/**", "/ai/**"};
        registry.addResourceHandler(patterns).addResourceLocations(fileLocation);
    }
}
