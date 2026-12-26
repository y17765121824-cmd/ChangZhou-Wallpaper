package com.monster.wallpaper.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.monster.wallpaper.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;

@Mapper
public interface UserMapper extends BaseMapper<User> {
    @Update("<script>" +
            "UPDATE user " +
            "SET video_download_count = CASE " +
            "  WHEN video_download_date IS NULL OR video_download_date != #{today} THEN 1 " +
            "  ELSE video_download_count + 1 " +
            "END, " +
            "video_download_date = #{today} " +
            "WHERE id = #{userId}" +
            "</script>")
    int incrementVideoDownloadCount(@Param("userId") Long userId, @Param("today") LocalDate today);
}
