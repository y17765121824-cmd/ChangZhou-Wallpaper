package com.monster.wallpaper.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.monster.wallpaper.entity.ImageInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Update;

/**
 * 图片信息 Mapper
 */
@Mapper
public interface ImageInfoMapper extends BaseMapper<ImageInfo> {

    /**
     * 原子性浏览次数 +1（避免读后再写的并发覆盖问题）
     */
    @Update("UPDATE image_info SET view_count = view_count + 1 WHERE id = #{id}")
    int incrViewCount(Long id);

    /**
     * 原子性点赞数 +1
     */
    @Update("UPDATE image_info SET like_count = like_count + 1 WHERE id = #{id}")
    int incrLikeCount(Long id);

    /**
     * 原子性点赞数 -1（不低于 0）
     */
    @Update("UPDATE image_info SET like_count = GREATEST(like_count - 1, 0) WHERE id = #{id}")
    int decrLikeCount(Long id);
}
