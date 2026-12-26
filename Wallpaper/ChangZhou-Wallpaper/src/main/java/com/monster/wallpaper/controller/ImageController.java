package com.monster.wallpaper.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.monster.wallpaper.common.Result;
import com.monster.wallpaper.dto.GenerateImageDTO;
import com.monster.wallpaper.dto.ImageQueryDTO;
import com.monster.wallpaper.entity.ImageInfo;
import com.monster.wallpaper.entity.User;
import com.monster.wallpaper.enums.VipPlan;
import com.monster.wallpaper.mapper.UserMapper;
import com.monster.wallpaper.service.DownloadRecordService;
import com.monster.wallpaper.service.AsyncGenerateService;
import com.monster.wallpaper.service.ImageInfoService;
import com.monster.wallpaper.service.ImageLikeService;
import com.monster.wallpaper.service.ImageTagService;
import com.monster.wallpaper.service.SecurityHelper;
import com.monster.wallpaper.service.VipService;
import com.monster.wallpaper.entity.DownloadRecord;
import com.monster.wallpaper.entity.GenerateRateLimit;
import lombok.extern.slf4j.Slf4j;
import com.monster.wallpaper.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 图片接口
 */
@Slf4j
@RestController
@RequestMapping("/api/images")
@RequiredArgsConstructor
public class ImageController {

    private final ImageInfoService imageInfoService;
    private final ImageLikeService imageLikeService;
    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final VipService vipService;
    private final SecurityHelper securityHelper;
    private final DownloadRecordService downloadRecordService;
    private final ImageTagService imageTagService;
    private final AsyncGenerateService asyncGenerateService;

    /** 生成频率限制：同一用户 60 秒内最多 3 次 */
    private static final long RATE_LIMIT_WINDOW_MS = 60_000L;
    private static final int RATE_LIMIT_MAX_PER_WINDOW = 3;
    /** userId → GenerateRateLimit 映射 */
    private final Map<Long, GenerateRateLimit> rateLimitMap = new java.util.concurrent.ConcurrentHashMap<>();

    /** 文件存储根目录 */
    @Value("${file.upload-dir}")
    private String uploadDir;

    /**
     * 图片上传
     * POST /api/images/upload
     *
     * @param file          上传的文件
     * @param imageCategory 图片分类（avatar/wallpaper/4k/anime）
     * @param imageName     自定义图片名称（可选，为空时使用原始文件名）
     */
    @PostMapping("/upload")
    public Result<ImageInfo> upload(@RequestParam("file") MultipartFile file,
                                    @RequestParam("imageCategory") String imageCategory,
                                    @RequestParam(value = "imageName", required = false) String imageName,
                                    HttpServletRequest request) {
        try {
            Long userId = (Long) request.getAttribute("userId");
            if (userId == null) return Result.fail(401, "未登录");
            ImageInfo imageInfo = imageInfoService.uploadImage(file, imageCategory, imageName, userId);
            return Result.success("上传成功", imageInfo);
        } catch (IllegalArgumentException e) {
            return Result.fail(400, e.getMessage());
        } catch (Exception e) {
            log.error("上传失败", e);
            return Result.fail("上传失败：" + e.getMessage());
        }
    }

    /**
     * AI 图片生成（DALL-E 3 / Grok Video 3 等）
     * POST /api/images/generate
     *
     * 异步化：提交后立即返回 taskId，前端轮询 /generate/status 获取结果。
     * 避免同步阻塞 Tomcat HTTP 线程（视频生成可能耗时 10 分钟）。
     *
     * @param dto prompt + imageCategory + imageName（可选）
     */
    @PostMapping("/generate")
    public Result<Map<String, Object>> generate(@Valid @RequestBody GenerateImageDTO dto, HttpServletRequest request) {
        Long userId = securityHelper.getLoggedInUserId(request);
        if (userId == null) return Result.fail(401, "未登录");

        // 频率限制检查
        long now = System.currentTimeMillis();
        GenerateRateLimit limit = rateLimitMap.get(userId);
        if (limit != null) {
            long elapsed = now - limit.getLastGenerateTime();
            if (elapsed < RATE_LIMIT_WINDOW_MS && limit.getCount() >= RATE_LIMIT_MAX_PER_WINDOW) {
                return Result.fail(429, String.format("生成请求过于频繁，请稍后再试（%d 秒内最多 %d 次）",
                        RATE_LIMIT_WINDOW_MS / 1000, RATE_LIMIT_MAX_PER_WINDOW));
            }
            if (elapsed >= RATE_LIMIT_WINDOW_MS) {
                // 窗口过期，重置计数
                limit.setCount(1);
                limit.setLastGenerateTime(now);
            } else {
                limit.setCount(limit.getCount() + 1);
            }
        } else {
            rateLimitMap.put(userId, new GenerateRateLimit(userId));
        }

        // 提交异步任务，立即返回 taskId
        String taskId = UUID.randomUUID().toString();
        try {
            asyncGenerateService.executeAsync(taskId, userId, () -> imageInfoService.generateImage(
                    dto.getPrompt(), dto.getImageCategory(), dto.getImageName(),
                    dto.getModel(), dto.getAspectRatio(), dto.getImageSize(),
                    dto.getSize(), dto.getQuality(),
                    dto.getVideoDuration(),
                    dto.getImages(),
                    dto.getNegativePrompt(),
                    userId));
        } catch (Exception e) {
            log.error("提交 AI 生成任务失败", e);
            return Result.fail("提交生成任务失败：" + e.getMessage());
        }

        Map<String, Object> data = new HashMap<>();
        data.put("taskId", taskId);
        return Result.success("已提交生成任务", data);
    }

    /**
     * 查询 AI 异步生成任务状态
     * GET /api/images/generate/status?taskId=xxx
     *
     * @return status: RUNNING / COMPLETED / FAILED / CANCELLED；完成时含 imageInfo
     */
    @GetMapping("/generate/status")
    public Result<Map<String, Object>> generateStatus(@RequestParam String taskId, HttpServletRequest request) {
        Long userId = securityHelper.getLoggedInUserId(request);
        if (userId == null) return Result.fail(401, "未登录");

        AsyncGenerateService.TaskInfo info = asyncGenerateService.getTaskStatus(taskId);
        if (info == null) return Result.fail(404, "任务不存在");
        // 权限校验：只能查自己的任务
        if (!userId.equals(info.getUserId())) return Result.fail(403, "无权访问该任务");

        Map<String, Object> data = new HashMap<>();
        data.put("taskId", info.getTaskId());
        data.put("status", info.getStatus().name());
        if (info.getStatus() == AsyncGenerateService.TaskStatus.COMPLETED) {
            data.put("imageInfo", info.getResult());
        } else if (info.getStatus() == AsyncGenerateService.TaskStatus.FAILED) {
            data.put("errorMessage", info.getErrorMessage());
        }
        return Result.success(data);
    }

    /**
     * 将 AI 暂存图片移入指定分类（物理文件移动 + 元数据更新）
     * POST /api/images/save-to-library
     *
     * @param id            图片ID
     * @param imageCategory 目标分类
     */
    @PostMapping("/save-to-library")
    public Result<ImageInfo> saveToLibrary(@RequestParam Long id,
                                           @RequestParam String imageCategory) {
        try {
            ImageInfo imageInfo = imageInfoService.saveToLibrary(id, imageCategory);
            return Result.success("存入成功", imageInfo);
        } catch (IllegalArgumentException e) {
            return Result.fail(400, e.getMessage());
        } catch (Exception e) {
            log.error("存入失败", e);
            return Result.fail("存入失败：" + e.getMessage());
        }
    }

    /**
     * 我的作品列表（分页，按上传时间倒序）
     * GET /api/images/my-works
     */
    @GetMapping("/my-works")
    public Result<Page<ImageInfo>> myWorks(HttpServletRequest request,
                                           @RequestParam(defaultValue = "1") Integer pageNum,
                                           @RequestParam(defaultValue = "12") Integer pageSize) {
        Long userId = (Long) request.getAttribute("userId");
        if (userId == null) return Result.fail(401, "未登录");
        ImageQueryDTO dto = new ImageQueryDTO();
        dto.setPageNum(pageNum);
        dto.setPageSize(pageSize);
        dto.setOnlyEnabled(true);
        Page<ImageInfo> page = imageInfoService.queryMyWorks(userId, dto);
        return Result.success(page);
    }

    /**
     * 分页查询
     * GET /api/images/list
     * VIP 权限：
     *  - 非 VIP 用户在"全部"视图下不返回视频分类
     *  - 非 VIP 用户显式查询 video 分类时仍返回（用于模糊预览锁屏），但前端会做模糊处理
     */
    @GetMapping("/list")
    public Result<Page<ImageInfo>> list(ImageQueryDTO dto, HttpServletRequest request) {
        Long userId = securityHelper.getLoggedInUserId(request);
        boolean isVip = isActiveVip(userId);
        // 非VIP用户在"全部"（未指定分类）视图下排除视频
        if (!isVip && !StringUtils.hasText(dto.getImageCategory())) {
            dto.setExcludeVideo(true);
        }
        Page<ImageInfo> page = imageInfoService.queryPage(dto);
        // 登录用户：填充 liked + favorited 字段（点赞 = 收藏）
        if (userId != null && !page.getRecords().isEmpty()) {
            List<Long> ids = page.getRecords().stream().map(ImageInfo::getId).collect(Collectors.toList());
            Set<Long> likedIds = imageLikeService.findLikedImageIds(userId, ids);
            page.getRecords().forEach(img -> {
                img.setLiked(likedIds.contains(img.getId()));
                img.setFavorited(likedIds.contains(img.getId()));
            });
        } else if (userId == null) {
            page.getRecords().forEach(img -> {
                img.setLiked(false);
                img.setFavorited(false);
            });
        }
        return Result.success(page);
    }

    /**
     * 图片详情（浏览次数 +1）
     * GET /api/images/detail/{id}
     * 视频资源需要 VIP 权限
     */
    @GetMapping("/detail/{id}")
    public Result<ImageInfo> detail(@PathVariable Long id, HttpServletRequest request) {
        ImageInfo imageInfo = imageInfoService.getDetailAndIncrView(id);
        if (imageInfo == null) {
            return Result.fail(404, "图片不存在");
        }
        // 视频资源需要有效 VIP 权限
        if ("video".equalsIgnoreCase(imageInfo.getImageCategory())) {
            Long userId = securityHelper.getLoggedInUserId(request);
            if (!isActiveVip(userId)) {
                return Result.fail(403, "VIP 专享内容，请先开通 VIP 套餐");
            }
        }
        Long userId = securityHelper.getLoggedInUserId(request);
        imageInfo.setLiked(userId != null && imageLikeService.isLiked(userId, id));
        return Result.success(imageInfo);
    }

    /**
     * 更新图片信息（名称、分类、启用状态）
     * PUT /api/images/update
     */
    @PutMapping("/update")
    public Result<ImageInfo> update(@RequestBody ImageInfo imageInfo) {
        try {
            ImageInfo updated = imageInfoService.updateImageInfo(imageInfo);
            return Result.success("更新成功", updated);
        } catch (IllegalArgumentException e) {
            return Result.fail(400, e.getMessage());
        } catch (Exception e) {
            log.error("更新失败", e);
            return Result.fail("更新失败：" + e.getMessage());
        }
    }

    /**
     * 删除图片（同时删除物理文件）
     * DELETE /api/images/delete/{id}
     */
    @DeleteMapping("/delete/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        try {
            boolean ok = imageInfoService.deleteImage(id);
            if (!ok) {
                return Result.fail(404, "资源不存在");
            }
            return Result.success("删除成功", null);
        } catch (Exception e) {
            log.error("删除失败", e);
            return Result.fail("删除失败：" + e.getMessage());
        }
    }

    /**
     * 图片下载（附件方式，文件名为原名称）
     * GET /api/images/download/{id}
     */
    @GetMapping("/download/{id}")
    public void download(@PathVariable Long id, HttpServletRequest request, HttpServletResponse response) throws IOException {
        Long userId = (Long) request.getAttribute("userId");
        ImageInfo imageInfo = imageInfoService.getById(id);
        if (imageInfo == null) {
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":404,\"message\":\"图片不存在\"}");
            return;
        }
        // 视频资源需要有效 VIP，且检查每日下载限额并计数
        if ("video".equalsIgnoreCase(imageInfo.getImageCategory())) {
            User user = userId != null ? userMapper.selectById(userId) : null;
            if (!vipService.isActiveVip(user)) {
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"code\":403,\"message\":\"VIP 专享内容，请先开通 VIP 套餐\"}");
                return;
            }
            // 检查并消耗当日下载配额
            if (!vipService.tryConsumeVideoQuota(user)) {
                VipPlan plan = vipService.getActivePlan(user);
                int limit = plan != null ? plan.getDailyVideoLimit() : 0;
                int used = vipService.getTodayVideoDownloadCount(user);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"code\":429,\"message\":\"今日视频下载次数已达上限（"
                        + limit + " 次/天），已使用 " + used + " 次，请明日再试或升级套餐\"}");
                return;
            }
            log.info("用户 {} 下载视频 {}，套餐 {}，今日第 {} 次",
                    userId, id, vipService.getActivePlan(user).getName(),
                    vipService.getTodayVideoDownloadCount(user));
        }

        // 数据库存的是相对路径，去掉开头 / 后拼接到根目录
        String relativePath = imageInfo.getImagePath();
        if (relativePath.startsWith("/")) {
            relativePath = relativePath.substring(1);
        }
        Path filePath = Paths.get(uploadDir, relativePath).toAbsolutePath();

        // 记录下载日志
        if (userId != null) {
            downloadRecordService.recordDownload(userId, id,
                    imageInfo.getImageName(), imageInfo.getImageCategory());
        }

        if (!Files.exists(filePath)) {
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":404,\"message\":\"文件不存在\"}");
            return;
        }

        // 文件名 URL 编码，避免中文乱码
        String fileName = URLEncoder.encode(
                StringUtils.hasText(imageInfo.getImageName()) ? imageInfo.getImageName() : "download",
                StandardCharsets.UTF_8);
        response.setContentType("application/octet-stream");
        response.setHeader("Content-Disposition", "attachment; filename=" + fileName);
        response.setContentLengthLong(Files.size(filePath));

        try (OutputStream os = response.getOutputStream()) {
            Files.copy(filePath, os);
            os.flush();
        }
    }

    // ==================== 点赞相关 ====================

    /**
     * 点赞
     * POST /api/images/like/{id}
     */
    @PostMapping("/like/{id}")
    public Result<Map<String, Object>> like(@PathVariable Long id, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        if (userId == null) {
            return Result.fail(401, "未登录");
        }
        try {
            imageLikeService.like(userId, id); // 幂等：已点赞则不重复
            // 返回最新点赞数与状态（点赞后必然为已点赞）
            ImageInfo latest = imageInfoService.getById(id);
            Map<String, Object> data = Map.of(
                    "liked", true,
                    "likeCount", latest != null && latest.getLikeCount() != null ? latest.getLikeCount() : 0
            );
            return Result.success("点赞成功", data);
        } catch (IllegalArgumentException e) {
            return Result.fail(400, e.getMessage());
        } catch (Exception e) {
            log.error("点赞失败", e);
            return Result.fail("点赞失败：" + e.getMessage());
        }
    }

    /**
     * 取消点赞
     * POST /api/images/unlike/{id}
     */
    @PostMapping("/unlike/{id}")
    public Result<Map<String, Object>> unlike(@PathVariable Long id, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        if (userId == null) {
            return Result.fail(401, "未登录");
        }
        try {
            imageLikeService.unlike(userId, id); // 幂等：未点赞则不操作
            // 取消点赞后必然为未点赞
            ImageInfo latest = imageInfoService.getById(id);
            Map<String, Object> data = Map.of(
                    "liked", false,
                    "likeCount", latest != null && latest.getLikeCount() != null ? latest.getLikeCount() : 0
            );
            return Result.success("已取消点赞", data);
        } catch (Exception e) {
            log.error("取消点赞失败", e);
            return Result.fail("取消点赞失败：" + e.getMessage());
        }
    }

    /**
     * 切换点赞状态
     * POST /api/images/toggle-like/{id}
     */
    @PostMapping("/toggle-like/{id}")
    public Result<Map<String, Object>> toggleLike(@PathVariable Long id, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        if (userId == null) {
            return Result.fail(401, "未登录");
        }
        try {
            boolean liked = imageLikeService.toggleLike(userId, id);
            ImageInfo latest = imageInfoService.getById(id);
            Map<String, Object> data = Map.of(
                    "liked", liked,
                    "likeCount", latest != null && latest.getLikeCount() != null ? latest.getLikeCount() : 0
            );
            return Result.success(liked ? "点赞成功" : "已取消点赞", data);
        } catch (IllegalArgumentException e) {
            return Result.fail(400, e.getMessage());
        } catch (Exception e) {
            log.error("切换点赞失败", e);
            return Result.fail("操作失败：" + e.getMessage());
        }
    }

    /**
     * 我的点赞列表（分页，按点赞时间倒序）
     * GET /api/images/my-likes
     */
    @GetMapping("/my-likes")
    public Result<Page<ImageInfo>> myLikes(HttpServletRequest request,
                                           @RequestParam(defaultValue = "1") Integer pageNum,
                                           @RequestParam(defaultValue = "12") Integer pageSize) {
        Long userId = (Long) request.getAttribute("userId");
        if (userId == null) {
            return Result.fail(401, "未登录");
        }
        Page<ImageInfo> page = imageLikeService.pageMyLiked(userId, pageNum, pageSize);
        return Result.success(page);
    }

    /**
     * 我的收藏列表（与点赞同一数据源）
     * GET /api/images/my-favorites
     */
    @GetMapping("/my-favorites")
    public Result<Page<ImageInfo>> myFavorites(HttpServletRequest request,
                                               @RequestParam(defaultValue = "1") Integer pageNum,
                                               @RequestParam(defaultValue = "12") Integer pageSize) {
        Long userId = (Long) request.getAttribute("userId");
        if (userId == null) {
            return Result.fail(401, "未登录");
        }
        Page<ImageInfo> page = imageLikeService.pageMyLiked(userId, pageNum, pageSize);
        return Result.success(page);
    }

    /**
     * 我的下载历史（分页，按下载时间倒序）
     * GET /api/images/my-downloads
     */
    @GetMapping("/my-downloads")
    public Result<Page<DownloadRecord>> myDownloads(HttpServletRequest request,
                                                     @RequestParam(defaultValue = "1") Integer pageNum,
                                                     @RequestParam(defaultValue = "12") Integer pageSize) {
        Long userId = (Long) request.getAttribute("userId");
        if (userId == null) {
            return Result.fail(401, "未登录");
        }
        Page<DownloadRecord> page = downloadRecordService.queryMyDownloads(userId, pageNum, pageSize);
        return Result.success(page);
    }

    /**
     * 获取所有标签（按使用次数降序）
     * GET /api/images/tags
     */
    @GetMapping("/tags")
    public Result<List<Map<String, Object>>> getAllTags() {
        return Result.success(imageTagService.getAllTags());
    }

    /**
     * 每日推荐壁纸（按日期轮换，无需登录）
     * GET /api/images/daily
     */
    @GetMapping("/daily")
    public Result<ImageInfo> dailyWallpaper() {
        ImageInfo image = imageInfoService.getDailyWallpaper();
        return image != null ? Result.success(image) : Result.fail(404, "暂无可用资源");
    }

    /**
     * 判断用户当前是否为有效 VIP（等级 > 0 且未过期）
     */
    private boolean isActiveVip(Long userId) {
        if (userId == null) return false;
        User user = userMapper.selectById(userId);
        return vipService.isActiveVip(user);
    }
}
