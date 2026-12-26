package com.monster.wallpaper.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.monster.wallpaper.dto.DallEResponseDTO;
import com.monster.wallpaper.dto.ImageQueryDTO;
import com.monster.wallpaper.entity.ImageInfo;
import com.monster.wallpaper.mapper.ImageInfoMapper;
import com.monster.wallpaper.service.CacheService;
import com.monster.wallpaper.service.ImageInfoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 图片信息服务实现
 */
@Slf4j
@Service
public class ImageInfoServiceImpl extends ServiceImpl<ImageInfoMapper, ImageInfo> implements ImageInfoService {

    /** 文件存储根目录 */
    @Value("${file.upload-dir}")
    private String uploadDir;

    /** AI API Key */
    @Value("${openai.api-key}")
    private String aiApiKey;

    /** AI API base URL */
    @Value("${openai.base-url:https://api.lk888.ai}")
    private String aiBaseUrl;

    /** Agnes Video API Key */
    @Value("${agnes.api-key}")
    private String agnesApiKey;

    /** Agnes Video API base URL */
    @Value("${agnes.base-url:https://apihub.agnes-ai.com/v1}")
    private String agnesBaseUrl;

    /** OpenAI RestClient（由 OpenAiConfig 创建） */
    private final RestClient openAiRestClient;

    /** Redis 缓存服务 */
    private final CacheService cacheService;

    private final ObjectMapper mapper = new ObjectMapper();

    /** 正常的 HttpClient（不信任所有证书） */
    private final HttpClient aiHttpClient;

    public ImageInfoServiceImpl(RestClient openAiRestClient, CacheService cacheService) {
        this.openAiRestClient = openAiRestClient;
        this.cacheService = cacheService;
        // 使用系统默认 trust store，禁止绕过证书校验
        this.aiHttpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(30))
                .build();
    }

    /** 用原生 HttpClient 发 POST JSON 请求 */
    private String postJson(String path, Map<String, Object> body) {
        try {
            byte[] reqBytes = mapper.writeValueAsBytes(body);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(aiBaseUrl + path))
                    .timeout(Duration.ofSeconds(90))
                    .header("Authorization", "Bearer " + aiApiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(reqBytes))
                    .build();
            HttpResponse<byte[]> response = aiHttpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
            return new String(response.body());
        } catch (Exception e) {
            throw new RuntimeException("AI API 请求失败: " + e.getMessage(), e);
        }
    }

    /** 用原生 HttpClient 发 GET 请求 */
    private String getJson(String path) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(aiBaseUrl + path))
                    .timeout(Duration.ofSeconds(30))
                    .header("Authorization", "Bearer " + aiApiKey)
                    .GET()
                    .build();
            HttpResponse<byte[]> response = aiHttpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
            return new String(response.body());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public ImageInfo uploadImage(MultipartFile file, String imageCategory, String imageName, Long userId) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("上传文件不能为空");
        }
        if (!StringUtils.hasText(imageCategory)) {
            throw new IllegalArgumentException("图片分类不能为空");
        }

        // 原始文件名
        String originalName = file.getOriginalFilename();
        if (!StringUtils.hasText(originalName)) {
            throw new IllegalArgumentException("文件名不能为空");
        }
        String ext = "";
        int dotIdx = originalName.lastIndexOf('.');
        if (dotIdx >= 0) {
            ext = originalName.substring(dotIdx);
        }

        // 最终入库的图片名称：优先使用自定义名称，没传则用原始文件名
        String finalImageName = StringUtils.hasText(imageName) ? imageName.trim() : originalName;

        // 按日期分目录：/uploads/avatar/2026/08/xxxx.jpg
        LocalDate today = LocalDate.now();
        String yearMonth = String.format("%04d/%02d", today.getYear(), today.getMonthValue());

        // UUID 重命名防止冲突
        String newFileName = UUID.randomUUID().toString().replace("-", "") + ext;

        // 相对路径（存数据库）
        String relativePath = "/" + imageCategory + "/" + yearMonth + "/" + newFileName;

        // 物理路径
        Path physicalPath = Paths.get(uploadDir, imageCategory, yearMonth, newFileName).toAbsolutePath().normalize();
        try {
            Files.createDirectories(physicalPath.getParent());
            file.transferTo(physicalPath.toFile());
            log.info("文件保存成功: {}", physicalPath);

            // 验证文件确实存在
            if (!Files.exists(physicalPath)) {
                log.error("文件保存后验证失败: {}", physicalPath);
                throw new RuntimeException("文件保存验证失败");
            }
        } catch (IOException e) {
            log.error("保存文件失败：{}", physicalPath, e);
            throw new RuntimeException("文件保存失败：" + e.getMessage());
        }

        // 入库
        ImageInfo imageInfo = new ImageInfo();
        imageInfo.setUserId(userId);
        imageInfo.setImageName(finalImageName);
        imageInfo.setImageCategory(imageCategory);
        imageInfo.setImagePath(relativePath);
        imageInfo.setFileSize(file.getSize());
        imageInfo.setUploadTime(LocalDateTime.now());
        imageInfo.setViewCount(0);
        imageInfo.setIsEnabled(1);
        save(imageInfo);
        // 新图片上传 → 清除列表缓存
        cacheService.invalidateList();
        return imageInfo;
    }

    @Override
    public Page<ImageInfo> queryPage(ImageQueryDTO dto) {
        // 尝试从 Redis 列表缓存获取
        String category = org.springframework.util.StringUtils.hasText(dto.getImageCategory())
                ? dto.getImageCategory() : "all";
        String sort = dto.getSort() != null ? dto.getSort() : "newest";
        String keyword = dto.getKeyword() != null ? dto.getKeyword() : "";
        int pageNum = dto.getPageNum() != null ? dto.getPageNum() : 1;
        int pageSize = dto.getPageSize() != null ? dto.getPageSize() : 10;

        Object cached = cacheService.getList(category, sort, keyword, pageNum, pageSize);
        if (cached instanceof Page cachedPage) {
            return cachedPage;
        }

        int pn = dto.getPageNum() == null ? 1 : dto.getPageNum();
        int ps = dto.getPageSize() == null ? 10 : dto.getPageSize();

        Page<ImageInfo> page = new Page<>(pn, ps);
        LambdaQueryWrapper<ImageInfo> wrapper = new LambdaQueryWrapper<>();

        if (StringUtils.hasText(dto.getImageCategory())) {
            wrapper.eq(ImageInfo::getImageCategory, dto.getImageCategory());
        }
        // 主页不展示 AI 生成作品（AI 作品只出现在"我的作品"中）
        wrapper.ne(ImageInfo::getIsAi, 1);
        if (Boolean.TRUE.equals(dto.getOnlyEnabled())) {
            wrapper.eq(ImageInfo::getIsEnabled, 1);
        }
        // 非VIP用户在"全部"视图下排除视频分类
        if (Boolean.TRUE.equals(dto.getExcludeVideo())) {
            wrapper.ne(ImageInfo::getImageCategory, "video");
        }
        if (StringUtils.hasText(dto.getKeyword())) {
            wrapper.like(ImageInfo::getImageName, dto.getKeyword().trim());
        }
        // 排序：默认按上传时间倒序
        String sortMode = dto.getSort();
        if ("hot".equalsIgnoreCase(sortMode)) {
            wrapper.orderByDesc(ImageInfo::getViewCount);
        } else if ("size".equalsIgnoreCase(sortMode)) {
            wrapper.orderByDesc(ImageInfo::getFileSize);
        } else {
            wrapper.orderByDesc(ImageInfo::getUploadTime);
        }

        Page<ImageInfo> result = page(page, wrapper);
        // 写入缓存
        cacheService.setList(category, sort, keyword, pageNum, pageSize, result);
        return result;
    }

    @Override
    public Page<ImageInfo> queryMyWorks(Long userId, ImageQueryDTO dto) {
        int pn = dto.getPageNum() == null ? 1 : dto.getPageNum();
        int ps = dto.getPageSize() == null ? 10 : dto.getPageSize();

        Page<ImageInfo> page = new Page<>(pn, ps);
        LambdaQueryWrapper<ImageInfo> wrapper = new LambdaQueryWrapper<>();

        // 只查当前用户的 AI 生成作品（不包含普通上传的头像/壁纸等）
        wrapper.eq(ImageInfo::getUserId, userId);
        wrapper.eq(ImageInfo::getIsAi, 1);
        if (Boolean.TRUE.equals(dto.getOnlyEnabled())) {
            wrapper.eq(ImageInfo::getIsEnabled, 1);
        }
        // 支持按指定分类过滤；不传则展示全部（含 ai 暂存）
        if (StringUtils.hasText(dto.getImageCategory())) {
            wrapper.eq(ImageInfo::getImageCategory, dto.getImageCategory());
        }
        if (StringUtils.hasText(dto.getKeyword())) {
            wrapper.like(ImageInfo::getImageName, dto.getKeyword().trim());
        }
        // 排序：默认按上传时间倒序
        String sortMode = dto.getSort();
        if ("hot".equalsIgnoreCase(sortMode)) {
            wrapper.orderByDesc(ImageInfo::getViewCount);
        } else if ("size".equalsIgnoreCase(sortMode)) {
            wrapper.orderByDesc(ImageInfo::getFileSize);
        } else {
            wrapper.orderByDesc(ImageInfo::getUploadTime);
        }

        return page(page, wrapper);
    }

    @Override
    public ImageInfo getDetailAndIncrView(Long id) {
        // 尝试从Redis拿
        Object cached = cacheService.getDetail(id);
        if (cached instanceof ImageInfo cachedImg) {
            // 异步自增浏览计数（不阻塞返回）
            cacheService.incrView(id);
            cachedImg.setViewCount(cachedImg.getViewCount() + 1);
            return cachedImg;
        }

        ImageInfo imageInfo = getById(id);
        if (imageInfo == null) {
            return null;
        }
        // 原子性 SQL 自增（不依赖内存值，防止高并发下读-改-写被覆盖）
        baseMapper.incrViewCount(id);
        imageInfo.setViewCount((imageInfo.getViewCount() == null ? 0 : imageInfo.getViewCount()) + 1);

        // 写入缓存
        cacheService.setDetail(id, imageInfo);
        return imageInfo;
    }

    @Override
    public void incrViewCount(Long id) {
        baseMapper.incrViewCount(id);
    }

    @Override
    public ImageInfo updateImageInfo(ImageInfo imageInfo) {
        if (imageInfo == null || imageInfo.getId() == null) {
            throw new IllegalArgumentException("资源ID不能为空");
        }
        ImageInfo existing = getById(imageInfo.getId());
        if (existing == null) {
            throw new IllegalArgumentException("资源不存在");
        }
        // 仅允许更新名称、分类、启用状态，避免越权修改路径/大小等字段
        ImageInfo update = new ImageInfo();
        update.setId(imageInfo.getId());
        if (StringUtils.hasText(imageInfo.getImageName())) {
            update.setImageName(imageInfo.getImageName().trim());
        }
        if (StringUtils.hasText(imageInfo.getImageCategory())) {
            update.setImageCategory(imageInfo.getImageCategory().trim());
        }
        if (imageInfo.getIsEnabled() != null) {
            update.setIsEnabled(imageInfo.getIsEnabled());
        }
        updateById(update);
        // 清除缓存
        cacheService.delDetail(imageInfo.getId());
        cacheService.invalidateList();
        return getById(imageInfo.getId());
    }

    @Override
    public ImageInfo generateImage(String prompt, String imageCategory, String imageName,
                                   String model, String aspectRatio, String imageSize,
                                   String size, String quality,
                                   String videoDuration,
                                   java.util.List<String> images,
                                   String negativePrompt,
                                   Long userId) {
        if (!StringUtils.hasText(prompt)) {
            throw new IllegalArgumentException("描述词不能为空");
        }
        if (!StringUtils.hasText(imageCategory)) {
            throw new IllegalArgumentException("分类不能为空");
        }
        if (!StringUtils.hasText(model)) {
            model = "gpt-image-2";
        }

        // 生成时统一存到 "ai" 暂存分类，不自动放入用户选择的分类
        String saveCategory = "ai";
        boolean isVideoModel = "grok-video-3".equals(model) || "agnes-video-2.5".equals(model);
        Map<String, Object> body = buildModelRequestBody(model, prompt, negativePrompt, imageCategory,
                aspectRatio, imageSize, size, quality, videoDuration, images);

        log.info("提交 AI 生成任务，model={}, prompt={}, category={}", model, prompt, imageCategory);

        // 用原生 HttpClient (trust-all SSL) 发送请求
        String rawResp = postJson("/v1/media/generate", body);

        log.info("API 响应: {}", rawResp);

        // 尝试解析 sync 格式: data[0].url
        String syncUrl = tryExtractSyncUrl(rawResp);
        if (syncUrl != null) {
            log.info("响应为同步格式，直接下载: {}", syncUrl);
            if (isVideoModel) {
                return saveGeneratedVideo(syncUrl, prompt, imageName, saveCategory, userId);
            }
            byte[] imageBytes = downloadImageFromUrl(syncUrl);
            return saveGeneratedImage(imageBytes, saveCategory, prompt, imageName, userId);
        }

        // 尝试解析 base64 内联图片（Gemini 格式）
        byte[] inlineImage = tryExtractInlineImage(rawResp);
        if (inlineImage != null) {
            log.info("从响应中直接提取到内联图片，size={} bytes", inlineImage.length);
            return saveGeneratedImage(inlineImage, saveCategory, prompt, imageName, userId);
        }

        // 解析异步 task_id
        @SuppressWarnings("unchecked")
        Map<String, Object> respMap;
        try {
            respMap = mapper.readValue(rawResp, Map.class);
        } catch (Exception e) {
            throw new RuntimeException("解析 API 响应失败: " + rawResp, e);
        }

        Long taskId = extractTaskId(respMap, rawResp);

        log.info("任务已创建，taskId={}，开始轮询...", taskId);

        // 4. 轮询等待完成
        String resultUrl = pollTaskUntilComplete(taskId);

        // 5. 根据模型类型下载并保存
        if (isVideoModel) {
            return saveGeneratedVideo(resultUrl, prompt, imageName, saveCategory, userId);
        } else {
            byte[] imageBytes = downloadImageFromUrl(resultUrl);
            return saveGeneratedImage(imageBytes, saveCategory, prompt, imageName, userId);
        }
    }

    /**
     * Agnes Video 2.5 异步生成：创建任务并轮询直到完成
     *
     * @param prompt        提示词
     * @param imageCategory 分类
     * @param imageName     自定义名称
     * @param mode          text / keyframe / reference
     * @param aspectRatio   画幅比例
     * @param seconds       视频时长（4-12秒）
     * @param images        参考图片列表
     * @param audios        参考音频列表
     * @param videos        参考视频列表
     * @param firstFrame    首帧 URL
     * @param lastFrame     尾帧 URL
     * @param userId        用户 ID
     */
    private ImageInfo generateAgnesVideo(String prompt, String imageCategory, String imageName,
                                         String mode, String aspectRatio, String seconds,
                                         List<String> images, List<String> audios,
                                         List<Map<String, Object>> videos,
                                         String firstFrame, String lastFrame, Long userId) {
        Map<String, Object> body = new HashMap<>();
        body.put("model", "agnes-video-2.5");
        body.put("prompt", prompt);
        body.put("mode", mode != null ? mode : "text");
        if (StringUtils.hasText(aspectRatio)) body.put("aspect_ratio", aspectRatio);
        if (StringUtils.hasText(seconds)) body.put("seconds", seconds);
        body.put("size", "720P");

        if ("keyframe".equals(mode)) {
            if (StringUtils.hasText(firstFrame)) body.put("first_frame", firstFrame);
            if (StringUtils.hasText(lastFrame)) body.put("last_frame", lastFrame);
        } else if ("reference".equals(mode)) {
            if (images != null && !images.isEmpty()) body.put("images", images);
            if (audios != null && !audios.isEmpty()) body.put("audios", audios);
            if (videos != null && !videos.isEmpty()) body.put("videos", videos);
        }

        log.info("提交 Agnes Video 2.5 任务，prompt={}, mode={}, aspectRatio={}", prompt, mode, aspectRatio);
        String rawResp = agnesPostJson("/videos", body);

        // 解析任务 ID
        String videoId;
        try {
            Map<String, Object> respMap = mapper.readValue(rawResp, Map.class);
            Object id = respMap.get("id");
            if (!(id instanceof String) || !StringUtils.hasText((String) id)) {
                throw new RuntimeException("API 响应中未返回 video id: " + rawResp);
            }
            videoId = (String) id;
        } catch (Exception e) {
            throw new RuntimeException("解析 Agnes 任务创建响应失败: " + rawResp, e);
        }

        log.info("Agnes 任务已创建，videoId={}，开始轮询...", videoId);

        // 轮询等待完成
        String resultUrl = pollAgnesTaskUntilComplete(videoId);

        return saveGeneratedVideo(resultUrl, prompt, imageName, imageCategory, userId);
    }

    /** 向 Agnes API 发 POST JSON 请求 */
    private String agnesPostJson(String path, Map<String, Object> body) {
        try {
            byte[] reqBytes = mapper.writeValueAsBytes(body);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(agnesBaseUrl + path))
                    .timeout(Duration.ofSeconds(90))
                    .header("Authorization", "Bearer " + agnesApiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(reqBytes))
                    .build();
            HttpResponse<byte[]> response = aiHttpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
            return new String(response.body());
        } catch (Exception e) {
            throw new RuntimeException("Agnes API 请求失败: " + e.getMessage(), e);
        }
    }

    /** 查询 Agnes 视频任务状态 */
    private String agnesGetJson(String path) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(agnesBaseUrl + path))
                    .timeout(Duration.ofSeconds(30))
                    .header("Authorization", "Bearer " + agnesApiKey)
                    .GET()
                    .build();
            HttpResponse<byte[]> response = aiHttpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
            return new String(response.body());
        } catch (Exception e) {
            throw new RuntimeException("Agnes API 查询失败: " + e.getMessage(), e);
        }
    }

    /** 轮询 Agnes 视频任务直到完成或超时（最长 10 分钟，每 3 秒轮询一次） */
    private String pollAgnesTaskUntilComplete(String videoId) {
        long maxWaitMs = 10 * 60 * 1000;
        long pollIntervalMs = 3000;
        long startTime = System.currentTimeMillis();

        while (System.currentTimeMillis() - startTime < maxWaitMs) {
            try {
                Thread.sleep(pollIntervalMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("Agnes 视频生成任务被中断");
            }

            String raw = agnesGetJson("/videos/" + videoId);
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> statusMap = mapper.readValue(raw, Map.class);
                String status = (String) statusMap.get("status");
                Integer progress = statusMap.get("progress") != null
                        ? ((Number) statusMap.get("progress")).intValue() : 0;

                log.info("Agnes 任务 videoId={} 状态: status={}, progress={}", videoId, status, progress);

                if ("completed".equals(status)) {
                    Object urlObj = statusMap.get("url");
                    if (urlObj instanceof String && StringUtils.hasText((String) urlObj)) {
                        log.info("Agnes 任务完成，videoUrl={}", urlObj);
                        return (String) urlObj;
                    }
                    throw new RuntimeException("Agnes 视频生成完成但未返回视频 URL");
                } else if ("failed".equals(status)) {
                    @SuppressWarnings("unchecked")
                    Map<String, String> error = (Map<String, String>) statusMap.get("error");
                    String errMsg = error != null && error.get("message") != null
                            ? error.get("message") : "未知错误";
                    throw new RuntimeException("Agnes 视频生成失败: " + errMsg);
                }
                // queued / in_progress: 继续轮询
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                log.warn("解析 Agnes 任务状态失败，videoId={}, raw={}", videoId, raw, e);
            }
        }

        throw new RuntimeException("Agnes 视频生成任务超时（videoId=" + videoId + "），已等待 10 分钟仍未完成，请稍后重试");
    }

    /** 根据模型构建不同的请求体 */
    private Map<String, Object> buildModelRequestBody(String model, String prompt, String negativePrompt,
                                                      String imageCategory,
                                                      String aspectRatio, String imageSize,
                                                      String size, String quality,
                                                      String videoDuration,
                                                      java.util.List<String> images) {
        Map<String, Object> params = new HashMap<>();
        Map<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("prompt", prompt);
        // 负面提示词（仅在有内容时注入）
        if (StringUtils.hasText(negativePrompt)) {
            body.put("negative_prompt", negativePrompt.trim());
        }

        if ("gpt-image-2".equals(model)) {
            params.put("size", StringUtils.hasText(size) ? size : "auto");
            params.put("n", 1);
            params.put("quality", StringUtils.hasText(quality) ? quality : "auto");
            params.put("response_format", "url");
        } else if ("grok-video-3".equals(model)) {
            // Grok Video 3：必填参数
            String ratio = StringUtils.hasText(aspectRatio) ? aspectRatio : "16:9";
            params.put("aspect_ratio", ratio);
            params.put("size", "720P");
            params.put("duration", StringUtils.hasText(videoDuration) ? videoDuration : "6");

            // 首帧参考图（最多1张）
            if (images != null && !images.isEmpty()) {
                params.put("images", List.of(images.get(0)));
            }
        } else {
            // Nano Banana 2: 前端传入优先，否则按分类推断
            String ratio = StringUtils.hasText(aspectRatio) ? aspectRatio : switch (imageCategory) {
                case "wallpaper" -> "16:9";
                case "avatar" -> "1:1";
                default -> "1:1";
            };
            String nanoSize = StringUtils.hasText(imageSize) ? imageSize : "2K";
            params.put("aspectRatio", ratio);
            params.put("imageSize", nanoSize);
            params.put("thinkingLevel", "minimal");

            // 参考图（最多14张）
            if (images != null && !images.isEmpty()) {
                params.put("images", images.size() > 14 ? images.subList(0, 14) : images);
            }
        }

        body.put("params", params);
        return body;
    }

    /** 判断字节数组是否是图片格式 */
    private boolean isImageBytes(byte[] bytes) {
        if (bytes.length < 4) return false;
        // PNG: 89 50 4E 47
        if (bytes[0] == (byte) 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G') return true;
        // JPEG: FF D8 FF
        if (bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xD8 && bytes[2] == (byte) 0xFF) return true;
        // WebP: RIFF
        if (bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F') return true;
        // GIF: GIF8
        if (bytes[0] == 'G' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == '8') return true;
        // BMP: BM
        if (bytes[0] == 'B' && bytes[1] == 'M') return true;
        return false;
    }

    /** 尝试从 sync 响应中提取 data[0].url */
    private String tryExtractSyncUrl(String rawResp) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> map = mapper.readValue(rawResp, Map.class);
            @SuppressWarnings("unchecked")
            java.util.List<Map<String, Object>> dataList = (java.util.List<Map<String, Object>>) map.get("data");
            if (dataList != null && !dataList.isEmpty()) {
                String url = (String) dataList.get(0).get("url");
                if (StringUtils.hasText(url)) return url;
            }
        } catch (Exception e) {
            log.debug("不是 sync data[].url 格式: {}", e.getMessage());
        }
        return null;
    }

    /** 尝试从响应中提取 base64 内联图片（Gemini 风格响应） */
    private byte[] tryExtractInlineImage(String rawResp) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> respMap = mapper.readValue(rawResp, Map.class);

            @SuppressWarnings("unchecked")
            java.util.List<Map<String, Object>> candidates = (java.util.List<Map<String, Object>>) respMap.get("candidates");
            if (candidates == null || candidates.isEmpty()) return null;

            Map<String, Object> candidate = candidates.get(0);
            @SuppressWarnings("unchecked")
            Map<String, Object> content = (Map<String, Object>) candidate.get("content");
            if (content == null) return null;

            @SuppressWarnings("unchecked")
            java.util.List<Map<String, Object>> parts = (java.util.List<Map<String, Object>>) content.get("parts");
            if (parts == null) return null;

            for (Map<String, Object> part : parts) {
                @SuppressWarnings("unchecked")
                Map<String, Object> inlineData = (Map<String, Object>) part.get("inlineData");
                if (inlineData != null) {
                    String base64 = (String) inlineData.get("data");
                    if (StringUtils.hasText(base64)) {
                        return java.util.Base64.getDecoder().decode(base64);
                    }
                }
            }
        } catch (Exception e) {
            log.debug("不是内联图片格式: {}", e.getMessage());
        }
        return null;
    }

    /** 从响应中提取 task_id（兼容嵌套和顶层两种格式） */
    private Long extractTaskId(Map<String, Object> respMap, String rawResp) {
        // 尝试 data.task_id
        @SuppressWarnings("unchecked")
        Map<String, Object> dataMap = (Map<String, Object>) respMap.get("data");
        if (dataMap != null) {
            Object tid = dataMap.get("task_id");
            if (tid instanceof Number) return ((Number) tid).longValue();
            if (tid instanceof String) return Long.parseLong((String) tid);
        }
        // 尝试顶层 task_id
        Object tid = respMap.get("task_id");
        if (tid instanceof Number) return ((Number) tid).longValue();
        if (tid instanceof String) return Long.parseLong((String) tid);

        throw new RuntimeException("API 响应中找不到 task_id: " + rawResp);
    }

    /** 轮询任务直到完成或超时（最长 10 分钟，每 5 秒轮询一次） */
    private String pollTaskUntilComplete(Long taskId) {
        long maxWaitMs = 10 * 60 * 1000;
        long pollIntervalMs = 5000;
        long startTime = System.currentTimeMillis();

        while (System.currentTimeMillis() - startTime < maxWaitMs) {
            try {
                Thread.sleep(pollIntervalMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("AI 生成任务被中断");
            }

            String raw = getJson("/v1/media/status?task_id=" + taskId);
            DallEResponseDTO statusResp;
            try {
                statusResp = mapper.readValue(raw, DallEResponseDTO.class);
            } catch (Exception e) {
                log.warn("解析任务状态失败，taskId={}, raw={}", taskId, raw, e);
                continue;
            }

            if (statusResp == null) {
                log.warn("查询任务状态返回空，taskId={}，继续轮询...", taskId);
                continue;
            }

            log.info("任务 taskId={} 状态: state={}, isFinal={}, progress={}",
                    taskId, statusResp.getState(), statusResp.getIsFinal(), statusResp.getProgress());

            if (Boolean.TRUE.equals(statusResp.getIsFinal())) {
                if ("success".equals(statusResp.getState())) {
                    String url = statusResp.getResultUrl();
                    if (!StringUtils.hasText(url)) {
                        throw new RuntimeException("AI 生成任务完成但未返回图片 URL");
                    }
                    log.info("AI 生成任务 taskId={} 完成，imageUrl={}", taskId, url);
                    return url;
                } else if ("failed".equals(statusResp.getState())) {
                    String err = StringUtils.hasText(statusResp.getError())
                            ? statusResp.getError()
                            : "未知错误";
                    throw new RuntimeException("AI 生成任务失败（taskId=" + taskId + "）：" + err);
                } else {
                    throw new RuntimeException("AI 生成任务异常结束（taskId=" + taskId + "），state=" + statusResp.getState());
                }
            }
        }

        throw new RuntimeException("AI 生成任务超时（taskId=" + taskId + "），已等待 10 分钟仍未完成，请稍后重试");
    }

    /**
     * 将生成的图片字节写入磁盘并入库（同步和异步路径共用）
     */

    @Override
    public ImageInfo saveToLibrary(Long id, String imageCategory) {
        if (!StringUtils.hasText(imageCategory)) {
            throw new IllegalArgumentException("目标分类不能为空");
        }
        ImageInfo existing = getById(id);
        if (existing == null) {
            throw new IllegalArgumentException("图片不存在");
        }
        if (!"ai".equals(existing.getImageCategory())) {
            throw new IllegalArgumentException("该图片不是 AI 生成的暂存图片");
        }

        String oldPath = existing.getImagePath();
        if (oldPath == null || !oldPath.startsWith("/ai/")) {
            throw new IllegalArgumentException("图片路径异常");
        }

        // 提取扩展名
        String ext = "";
        int dotIdx = oldPath.lastIndexOf('.');
        if (dotIdx >= 0) ext = oldPath.substring(dotIdx);
        String newFileName = java.util.UUID.randomUUID().toString().replace("-", "") + ext;
        LocalDate today = LocalDate.now();
        String yearMonth = String.format("%04d/%02d", today.getYear(), today.getMonthValue());
        String newPath = "/" + imageCategory + "/" + yearMonth + "/" + newFileName;

        Path oldPhysical = Paths.get(uploadDir, oldPath.substring(1)).toAbsolutePath().normalize();
        Path newPhysical = Paths.get(uploadDir, newPath.substring(1)).toAbsolutePath().normalize();
        try {
            java.nio.file.Files.createDirectories(newPhysical.getParent());
            java.nio.file.Files.move(oldPhysical, newPhysical);
        } catch (IOException e) {
            log.error("移动 AI 生成图片文件失败: {} -> {}", oldPhysical, newPhysical, e);
            throw new RuntimeException("移动文件失败: " + e.getMessage(), e);
        }

        ImageInfo update = new ImageInfo();
        update.setId(id);
        update.setImageCategory(imageCategory);
        update.setImagePath(newPath);
        update.setIsAi(0);
        updateById(update);

        cacheService.delDetail(id);
        cacheService.invalidateList();
        return getById(id);
    }

    private ImageInfo saveGeneratedImage(byte[] imageBytes, String imageCategory, String prompt, String imageName, Long userId) {
        String ext = ".png";
        LocalDate today = LocalDate.now();
        String yearMonth = String.format("%04d/%02d", today.getYear(), today.getMonthValue());
        String newFileName = UUID.randomUUID().toString().replace("-", "") + ext;
        String relativePath = "/" + imageCategory + "/" + yearMonth + "/" + newFileName;

        Path physicalPath = Paths.get(uploadDir, imageCategory, yearMonth, newFileName).toAbsolutePath().normalize();
        try {
            Files.createDirectories(physicalPath.getParent());
            Files.write(physicalPath, imageBytes);
            log.info("AI 生成图片已保存: {}", physicalPath);

            if (!Files.exists(physicalPath)) {
                throw new RuntimeException("文件保存验证失败");
            }
        } catch (IOException e) {
            log.error("保存 AI 生成图片失败：{}", physicalPath, e);
            throw new RuntimeException("文件保存失败：" + e.getMessage());
        }

        String finalImageName = StringUtils.hasText(imageName)
                ? imageName.trim()
                : (prompt.length() > 50 ? prompt.substring(0, 50) : prompt);

        ImageInfo imageInfo = new ImageInfo();
        imageInfo.setUserId(userId);
        imageInfo.setImageName(finalImageName);
        imageInfo.setImageCategory(imageCategory);
        imageInfo.setImagePath(relativePath);
        imageInfo.setFileSize((long) imageBytes.length);
        imageInfo.setUploadTime(LocalDateTime.now());
        imageInfo.setViewCount(0);
        imageInfo.setIsEnabled(1);
        imageInfo.setIsAi(1);
        save(imageInfo);

        log.info("AI 生成图片入库完成，id={}, name={}", imageInfo.getId(), finalImageName);
        cacheService.invalidateList();
        return imageInfo;
    }

    /**
     * 保存 AI 生成的视频（从 URL 下载并入库）
     */
    private ImageInfo saveGeneratedVideo(String videoUrl, String prompt, String imageName, String imageCategory, Long userId) {
        // 下载视频文件
        byte[] videoBytes = downloadVideoFromUrl(videoUrl);

        String ext = ".mp4";
        LocalDate today = LocalDate.now();
        String yearMonth = String.format("%04d/%02d", today.getYear(), today.getMonthValue());
        String newFileName = UUID.randomUUID().toString().replace("-", "") + ext;
        String relativePath = "/" + imageCategory + "/" + yearMonth + "/" + newFileName;

        Path physicalPath = Paths.get(uploadDir, imageCategory, yearMonth, newFileName).toAbsolutePath().normalize();
        try {
            Files.createDirectories(physicalPath.getParent());
            Files.write(physicalPath, videoBytes);
            log.info("AI 生成视频已保存: {}", physicalPath);

            if (!Files.exists(physicalPath)) {
                throw new RuntimeException("文件保存验证失败");
            }
        } catch (IOException e) {
            log.error("保存 AI 生成视频失败：{}", physicalPath, e);
            throw new RuntimeException("文件保存失败：" + e.getMessage(), e);
        }

        String finalImageName = StringUtils.hasText(imageName)
                ? imageName.trim()
                : (prompt.length() > 50 ? prompt.substring(0, 50) : prompt);

        ImageInfo imageInfo = new ImageInfo();
        imageInfo.setUserId(userId);
        imageInfo.setImageName(finalImageName);
        imageInfo.setImageCategory(imageCategory);
        imageInfo.setImagePath(relativePath);
        imageInfo.setFileSize((long) videoBytes.length);
        imageInfo.setUploadTime(LocalDateTime.now());
        imageInfo.setViewCount(0);
        imageInfo.setIsEnabled(1);
        imageInfo.setIsAi(1);
        save(imageInfo);

        log.info("AI 生成视频入库完成，id={}, name={}", imageInfo.getId(), finalImageName);
        cacheService.invalidateList();
        return imageInfo;
    }

    /**
     * 从 URL 下载图片字节（使用 Java 内置 HttpClient）
     */
    private byte[] downloadImageFromUrl(String imageUrl) {
        try {
            HttpClient client = HttpClient.newBuilder()
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .connectTimeout(Duration.ofSeconds(30))
                    .build();

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(imageUrl))
                    .timeout(Duration.ofSeconds(90))
                    .GET()
                    .build();

            HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());

            if (response.statusCode() != 200) {
                throw new RuntimeException("下载图片失败，HTTP " + response.statusCode());
            }

            byte[] bytes = response.body();
            if (bytes == null || bytes.length == 0) {
                throw new RuntimeException("下载的图片数据为空");
            }
            return bytes;
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("下载 AI 生成图片失败: " + e.getMessage(), e);
        }
    }

    /**
     * 从 URL 下载视频字节（使用 Java 内置 HttpClient）
     */
    private byte[] downloadVideoFromUrl(String videoUrl) {
        try {
            HttpClient client = HttpClient.newBuilder()
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .connectTimeout(Duration.ofSeconds(60))
                    .build();

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(videoUrl))
                    .timeout(Duration.ofSeconds(300))
                    .GET()
                    .build();

            HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());

            if (response.statusCode() != 200) {
                throw new RuntimeException("下载视频失败，HTTP " + response.statusCode());
            }

            byte[] bytes = response.body();
            if (bytes == null || bytes.length == 0) {
                throw new RuntimeException("下载的视频数据为空");
            }
            return bytes;
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("下载 AI 生成视频失败: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean deleteImage(Long id) {
        ImageInfo imageInfo = getById(id);
        if (imageInfo == null) {
            return false;
        }
        // 删除物理文件
        String relativePath = imageInfo.getImagePath();
        if (StringUtils.hasText(relativePath)) {
            if (relativePath.startsWith("/")) {
                relativePath = relativePath.substring(1);
            }
            Path physicalPath = Paths.get(uploadDir, relativePath).toAbsolutePath().normalize();
            try {
                Files.deleteIfExists(physicalPath);
                log.info("已删除物理文件: {}", physicalPath);
            } catch (IOException e) {
                log.warn("删除物理文件失败（记录仍会从数据库移除）: {}", physicalPath, e);
            }
        }
        // 删除数据库记录
        boolean deleted = removeById(id);
        // 清除缓存
        cacheService.delDetail(id);
        cacheService.invalidateList();
        return deleted;
    }

    @Override
    public ImageInfo getDailyWallpaper() {
        // 基于当天日期选择分类，确保每天只展示一个分类的推荐
        java.time.LocalDate today = LocalDate.now();
        int seed = today.getYear() * 10000 + today.getMonthValue() * 100 + today.getDayOfMonth();
        String[] categories = {"wallpaper", "4k", "anime", "avatar"};
        String targetCategory = categories[seed % categories.length];

        // 查询启用状态的非AI图片，按浏览次数排序取一条
        LambdaQueryWrapper<ImageInfo> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImageInfo::getIsEnabled, 1)
                .ne(ImageInfo::getIsAi, 1)
                .eq(ImageInfo::getImageCategory, targetCategory)
                .orderByDesc(ImageInfo::getViewCount)
                .last("LIMIT 1");
        ImageInfo daily = getOne(wrapper);
        if (daily != null) return daily;

        // fallback: 取任意启用图片
        wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImageInfo::getIsEnabled, 1)
                .ne(ImageInfo::getIsAi, 1)
                .orderByDesc(ImageInfo::getViewCount)
                .last("LIMIT 1");
        return getOne(wrapper);
    }
}
