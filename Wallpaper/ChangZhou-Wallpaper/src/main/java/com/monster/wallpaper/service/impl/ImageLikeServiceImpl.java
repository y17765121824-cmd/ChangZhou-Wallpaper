package com.monster.wallpaper.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.monster.wallpaper.entity.ImageInfo;
import com.monster.wallpaper.entity.ImageLike;
import com.monster.wallpaper.mapper.ImageInfoMapper;
import com.monster.wallpaper.mapper.ImageLikeMapper;
import com.monster.wallpaper.service.ImageLikeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 图片点赞服务实现
 * 通过事务保证 image_like 记录与 image_info.like_count 的一致性
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImageLikeServiceImpl extends ServiceImpl<ImageLikeMapper, ImageLike> implements ImageLikeService {

    private final ImageInfoMapper imageInfoMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean like(Long userId, Long imageId) {
        if (userId == null || imageId == null) {
            return false;
        }
        // 幂等：已点赞则直接返回 false
        if (isLiked(userId, imageId)) {
            return false;
        }
        // 校验图片存在
        ImageInfo image = imageInfoMapper.selectById(imageId);
        if (image == null) {
            throw new IllegalArgumentException("资源不存在");
        }

        // 插入点赞记录
        ImageLike record = new ImageLike();
        record.setUserId(userId);
        record.setImageId(imageId);
        record.setCreateTime(LocalDateTime.now());
        save(record);

        // 原子性 SQL 自增，避免并发覆盖
        imageInfoMapper.incrLikeCount(imageId);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean unlike(Long userId, Long imageId) {
        if (userId == null || imageId == null) {
            return false;
        }
        LambdaQueryWrapper<ImageLike> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImageLike::getUserId, userId).eq(ImageLike::getImageId, imageId);
        ImageLike existing = getOne(wrapper);
        if (existing == null) {
            return false;
        }
        // 删除点赞记录
        removeById(existing.getId());

        // 原子性 SQL 自减，不低于 0
        imageInfoMapper.decrLikeCount(imageId);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean toggleLike(Long userId, Long imageId) {
        if (isLiked(userId, imageId)) {
            unlike(userId, imageId);
            return false;
        }
        like(userId, imageId);
        return true;
    }

    @Override
    public boolean isLiked(Long userId, Long imageId) {
        if (userId == null || imageId == null) {
            return false;
        }
        LambdaQueryWrapper<ImageLike> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImageLike::getUserId, userId).eq(ImageLike::getImageId, imageId);
        return count(wrapper) > 0;
    }

    @Override
    public Set<Long> findLikedImageIds(Long userId, List<Long> imageIds) {
        if (userId == null || CollectionUtils.isEmpty(imageIds)) {
            return Collections.emptySet();
        }
        LambdaQueryWrapper<ImageLike> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImageLike::getUserId, userId).in(ImageLike::getImageId, imageIds);
        List<ImageLike> list = list(wrapper);
        if (CollectionUtils.isEmpty(list)) {
            return Collections.emptySet();
        }
        return list.stream().map(ImageLike::getImageId).collect(Collectors.toCollection(HashSet::new));
    }

    @Override
    public Page<ImageInfo> pageMyLiked(Long userId, Integer pageNum, Integer pageSize) {
        int page = pageNum == null ? 1 : pageNum;
        int size = pageSize == null ? 12 : pageSize;

        // 先分页查当前用户的点赞记录（按点赞时间倒序）
        Page<ImageLike> likePage = new Page<>(page, size);
        LambdaQueryWrapper<ImageLike> likeWrapper = new LambdaQueryWrapper<>();
        likeWrapper.eq(ImageLike::getUserId, userId).orderByDesc(ImageLike::getCreateTime);
        IPage<ImageLike> likedRecords = page(likePage, likeWrapper);

        Page<ImageInfo> result = new Page<>(page, size);
        result.setTotal(likedRecords.getTotal());
        if (CollectionUtils.isEmpty(likedRecords.getRecords())) {
            return result;
        }

        // 取出对应的图片（保持点赞顺序）
        List<Long> orderedImageIds = likedRecords.getRecords().stream()
                .map(ImageLike::getImageId).collect(Collectors.toList());
        LambdaQueryWrapper<ImageInfo> imgWrapper = new LambdaQueryWrapper<>();
        imgWrapper.in(ImageInfo::getId, orderedImageIds);
        List<ImageInfo> images = imageInfoMapper.selectList(imgWrapper);

        // 按点赞顺序重排
        java.util.Map<Long, ImageInfo> imgMap = images.stream()
                .collect(Collectors.toMap(ImageInfo::getId, i -> i, (a, b) -> a));
        List<ImageInfo> ordered = new java.util.ArrayList<>();
        for (Long id : orderedImageIds) {
            ImageInfo img = imgMap.get(id);
            if (img != null) {
                img.setLiked(true);
                ordered.add(img);
            }
        }
        result.setRecords(ordered);
        return result;
    }
}
