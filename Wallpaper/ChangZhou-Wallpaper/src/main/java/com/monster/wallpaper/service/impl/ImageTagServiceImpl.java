package com.monster.wallpaper.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.monster.wallpaper.entity.ImageTag;
import com.monster.wallpaper.entity.ImageTagRelation;
import com.monster.wallpaper.mapper.ImageTagMapper;
import com.monster.wallpaper.mapper.ImageTagRelationMapper;
import com.monster.wallpaper.service.ImageTagService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ImageTagServiceImpl implements ImageTagService {

    private final ImageTagMapper tagMapper;
    private final ImageTagRelationMapper relationMapper;

    @Override
    public List<Map<String, Object>> getAllTags() {
        LambdaQueryWrapper<ImageTag> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(ImageTag::getUsageCount);
        List<ImageTag> tags = tagMapper.selectList(wrapper);
        return tags.stream().map(tag -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", tag.getId());
            m.put("tagName", tag.getTagName());
            m.put("usageCount", tag.getUsageCount());
            return m;
        }).collect(Collectors.toList());
    }

    @Override
    public List<String> getTagsByImageId(Long imageId) {
        LambdaQueryWrapper<ImageTagRelation> relWrapper = new LambdaQueryWrapper<>();
        relWrapper.eq(ImageTagRelation::getImageId, imageId);
        List<ImageTagRelation> relations = relationMapper.selectList(relWrapper);
        if (relations.isEmpty()) return List.of();

        List<Long> tagIds = relations.stream().map(ImageTagRelation::getTagId).collect(Collectors.toList());
        LambdaQueryWrapper<ImageTag> tagWrapper = new LambdaQueryWrapper<>();
        tagWrapper.in(ImageTag::getId, tagIds);
        return tagMapper.selectList(tagWrapper).stream()
                .map(ImageTag::getTagName).collect(Collectors.toList());
    }

    @Override
    public void addTagToImage(Long imageId, String tagName) {
        // 查找或创建标签
        LambdaQueryWrapper<ImageTag> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImageTag::getTagName, tagName.trim());
        ImageTag tag = tagMapper.selectOne(wrapper);
        if (tag == null) {
            tag = new ImageTag();
            tag.setTagName(tagName.trim());
            tag.setUsageCount(1);
            tagMapper.insert(tag);
            log.info("创建新标签: {}", tagName);
        } else {
            tag.setUsageCount(tag.getUsageCount() + 1);
            tagMapper.updateById(tag);
        }

        // 检查是否已关联
        LambdaQueryWrapper<ImageTagRelation> relWrapper = new LambdaQueryWrapper<>();
        relWrapper.eq(ImageTagRelation::getImageId, imageId).eq(ImageTagRelation::getTagId, tag.getId());
        if (relationMapper.selectCount(relWrapper) > 0) return;

        ImageTagRelation relation = new ImageTagRelation();
        relation.setImageId(imageId);
        relation.setTagId(tag.getId());
        relationMapper.insert(relation);
    }

    @Override
    public void removeTagFromImage(Long imageId, String tagName) {
        LambdaQueryWrapper<ImageTag> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImageTag::getTagName, tagName.trim());
        ImageTag tag = tagMapper.selectOne(wrapper);
        if (tag == null) return;

        relationMapper.delete(new LambdaQueryWrapper<ImageTagRelation>()
                .eq(ImageTagRelation::getImageId, imageId).eq(ImageTagRelation::getTagId, tag.getId()));

        // 减少使用次数，若为0则删除标签
        int newCount = tag.getUsageCount() - 1;
        if (newCount <= 0) {
            tagMapper.deleteById(tag.getId());
        } else {
            tag.setUsageCount(newCount);
            tagMapper.updateById(tag);
        }
    }

    @Override
    public void setTagsForImage(Long imageId, List<String> tagNames) {
        // 先移除该图片的所有旧标签关联
        relationMapper.delete(new LambdaQueryWrapper<ImageTagRelation>()
                .eq(ImageTagRelation::getImageId, imageId));
        // 重新添加新标签
        if (tagNames != null) {
            tagNames.forEach(name -> addTagToImage(imageId, name));
        }
    }
}
