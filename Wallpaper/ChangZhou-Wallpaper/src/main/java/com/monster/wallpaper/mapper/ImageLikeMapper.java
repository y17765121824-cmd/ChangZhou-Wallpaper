package com.monster.wallpaper.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.monster.wallpaper.entity.ImageLike;
import org.apache.ibatis.annotations.Mapper;

/**
 * 图片点赞记录 Mapper
 */
@Mapper
public interface ImageLikeMapper extends BaseMapper<ImageLike> {
}
