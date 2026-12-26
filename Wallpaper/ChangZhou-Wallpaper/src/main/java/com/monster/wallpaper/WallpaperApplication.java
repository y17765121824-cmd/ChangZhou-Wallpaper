package com.monster.wallpaper;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 主启动类
 */
@SpringBootApplication
@MapperScan("com.monster.wallpaper.mapper")
public class WallpaperApplication {
    public static void main(String[] args) {
        SpringApplication.run(WallpaperApplication.class, args);
    }
}
