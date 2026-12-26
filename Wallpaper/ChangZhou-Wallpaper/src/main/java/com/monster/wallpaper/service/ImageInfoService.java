package com.monster.wallpaper.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.monster.wallpaper.dto.ImageQueryDTO;
import com.monster.wallpaper.entity.ImageInfo;
import org.springframework.web.multipart.MultipartFile;

/**
 * 图片信息服务接口
 */
public interface ImageInfoService extends IService<ImageInfo> {

    /**
     * 上传图片：保存文件到服务器目录，并入库
     *
     * @param file         上传的文件
     * @param imageCategory 图片分类
     * @param imageName    自定义图片名称（为空时使用原始文件名）
     * @param userId       创建者用户ID
     * @return 入库后的图片信息
     */
    ImageInfo uploadImage(MultipartFile file, String imageCategory, String imageName, Long userId);

    /**
     * 分页查询图片
     *
     * @param dto 查询参数
     * @return 分页结果
     */
    Page<ImageInfo> queryPage(ImageQueryDTO dto);

    /**
     * 查询图片详情，并让浏览次数 +1
     *
     * @param id 主键ID
     * @return 图片信息
     */
    ImageInfo getDetailAndIncrView(Long id);

    /**
     * 原子性地浏览次数 +1（高并发场景使用）
     *
     * @param id 主键ID
     */
    void incrViewCount(Long id);

    /**
     * 更新图片信息（仅更新名称、分类、启用状态，不修改文件）
     *
     * @param imageInfo 待更新的信息（必须包含 id）
     * @return 更新后的图片信息
     */
    ImageInfo updateImageInfo(ImageInfo imageInfo);

    /**
     * 删除图片：同时删除数据库记录和物理文件
     *
     * @param id 主键ID
     * @return 是否删除成功
     */
    boolean deleteImage(Long id);

    /**
     * AI 生成图片/视频：调用 AI 模型，下载生成的内容，保存到本地并入库
     *
     * @param prompt        生成描述词
     * @param imageCategory 目标分类
     * @param imageName     自定义名称（为空时使用 prompt 截断）
     * @param model         模型名称
     * @param aspectRatio   图片比例（Nano Banana 用）
     * @param imageSize     分辨率（Nano Banana 用）
     * @param size          尺寸（GPT Image 2 用）
     * @param quality       质量（GPT Image 2 用）
     * @param videoDuration 视频时长秒数（Grok Video 3 用，如 "6"/"10"）
     * @param images        参考图片列表
     * @param userId        创建者用户ID
     * @return 入库后的图片/视频信息
     */
    ImageInfo generateImage(String prompt, String imageCategory, String imageName,
                            String model, String aspectRatio, String imageSize,
                            String size, String quality,
                            String videoDuration,
                            java.util.List<String> images,
                            String negativePrompt,
                            Long userId);

    /**
     * 查询用户自己的作品列表（分页）
     *
     * @param userId   用户ID
     * @param dto      查询参数
     * @return 分页结果
     */
    Page<ImageInfo> queryMyWorks(Long userId, ImageQueryDTO dto);

    /**
     * 将 AI 暂存区的图片移入指定分类（物理文件移动 + 元数据更新）
     *
     * @param id            图片ID
     * @param imageCategory 目标分类
     * @return 更新后的图片信息
     */
    ImageInfo saveToLibrary(Long id, String imageCategory);

    /**
     * 获取每日推荐壁纸（按日期取最近的一条热门作品）
     */
    ImageInfo getDailyWallpaper();

    // getById(Long id) 不在此声明：直接使用 IService 父接口提供的 getById(Serializable id)
}
