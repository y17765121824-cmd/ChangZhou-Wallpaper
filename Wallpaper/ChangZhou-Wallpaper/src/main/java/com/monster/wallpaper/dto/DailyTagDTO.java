package com.monster.wallpaper.dto;

import lombok.Data;

@Data
public class DailyTagDTO {
    private Long imageId;
    private String imageName;
    private String imagePath;
    private String imageCategory;
    private Long viewCount;
    private Integer likeCount;
    private Long uploadTime;
    private String thumbnailUrl;
    private java.util.List<String> tags;
}
