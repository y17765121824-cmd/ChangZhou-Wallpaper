package com.monster.wallpaper.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 静态资源访问接口：直接读取本地文件并返回内容
 * 不依赖 Spring ResourceHandler，避免 Windows 路径兼容问题
 * 支持图片和视频，视频支持 Range 请求（拖动播放）
 */
@Slf4j
@RestController
public class StaticImageController {

    @Value("${file.upload-dir}")
    private String uploadDir;

    @GetMapping(value = {
        "/avatar/**",
        "/wallpaper/**",
        "/4k/**",
        "/anime/**",
        "/video/**",
        "/upload/**",
        "/ai/**"
    })
    public void serveFile(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String requestUri = request.getRequestURI();

        // 去掉开头的 /
        String relativePath = requestUri.startsWith("/") ? requestUri.substring(1) : requestUri;

        // 拼接完整文件路径
        Path filePath = Paths.get(uploadDir, relativePath).toAbsolutePath().normalize();

        // 安全检查：确保文件在 uploads 目录内，防止目录遍历攻击
        Path uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
        if (!filePath.startsWith(uploadRoot)) {
            log.warn("非法访问路径: {}", filePath);
            response.setStatus(403);
            return;
        }

        if (!Files.exists(filePath)) {
            log.warn("文件不存在: {}", filePath);
            response.setStatus(404);
            return;
        }

        String fileName = filePath.getFileName().toString().toLowerCase();
        String ext = getExt(fileName);
        String contentType = getContentType(ext);
        long fileSize = Files.size(filePath);

        // 视频类资源支持 Range 请求（用于拖动播放）
        String rangeHeader = request.getHeader("Range");
        if (isVideo(ext) && rangeHeader != null && rangeHeader.startsWith("bytes=")) {
            handleRangeRequest(filePath, contentType, fileSize, rangeHeader, response);
            return;
        }

        // 普通图片或非 Range 请求：一次性返回
        response.setContentType(contentType);
        response.setContentLengthLong(fileSize);

        try (OutputStream os = response.getOutputStream()) {
            Files.copy(filePath, os);
            os.flush();
        }
    }

    /**
     * 处理视频 Range 请求（支持拖动播放）
     */
    private void handleRangeRequest(Path filePath, String contentType, long fileSize,
                                    String rangeHeader, HttpServletResponse response) throws IOException {
        // 解析 Range: bytes=start-end
        String rangeValue = rangeHeader.substring("bytes=".length());
        String[] ranges = rangeValue.split("-");
        long start = Long.parseLong(ranges[0]);
        long end = ranges.length > 1 && !ranges[1].isEmpty() ? Long.parseLong(ranges[1]) : fileSize - 1;

        // 校验范围
        if (start > end || start >= fileSize) {
            response.setStatus(416); // Range Not Satisfiable
            response.setHeader("Content-Range", "bytes */" + fileSize);
            return;
        }

        long contentLength = end - start + 1;

        response.setStatus(206); // Partial Content
        response.setContentType(contentType);
        response.setContentLengthLong(contentLength);
        response.setHeader("Accept-Ranges", "bytes");
        response.setHeader("Content-Range", "bytes " + start + "-" + end + "/" + fileSize);

        try (RandomAccessFile raf = new RandomAccessFile(filePath.toFile(), "r")) {
            raf.seek(start);
            byte[] buffer = new byte[8192];
            long remaining = contentLength;
            OutputStream os = response.getOutputStream();
            while (remaining > 0) {
                int read = raf.read(buffer, 0, (int) Math.min(buffer.length, remaining));
                if (read == -1) break;
                os.write(buffer, 0, read);
                remaining -= read;
            }
            os.flush();
        }
    }

    /**
     * 根据扩展名获取 Content-Type
     */
    private String getContentType(String ext) {
        return switch (ext) {
            // 图片
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            case "gif" -> "image/gif";
            case "webp" -> "image/webp";
            case "bmp" -> "image/bmp";
            // 视频
            case "mp4" -> "video/mp4";
            case "webm" -> "video/webm";
            case "ogg", "ogv" -> "video/ogg";
            case "avi" -> "video/x-msvideo";
            case "mov" -> "video/quicktime";
            case "mkv" -> "video/x-matroska";
            // 默认
            default -> "application/octet-stream";
        };
    }

    /**
     * 判断是否是视频
     */
    private boolean isVideo(String ext) {
        return switch (ext) {
            case "mp4", "webm", "ogg", "ogv", "avi", "mov", "mkv" -> true;
            default -> false;
        };
    }

    private String getExt(String fileName) {
        int idx = fileName.lastIndexOf('.');
        return idx >= 0 ? fileName.substring(idx + 1) : "";
    }
}
