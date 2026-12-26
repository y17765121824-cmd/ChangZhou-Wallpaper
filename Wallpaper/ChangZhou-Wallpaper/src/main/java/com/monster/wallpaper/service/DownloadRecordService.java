package com.monster.wallpaper.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.monster.wallpaper.entity.DownloadRecord;

/**
 * 下载记录服务接口
 */
public interface DownloadRecordService {

    /**
     * 记录一次下载操作
     */
    void recordDownload(Long userId, Long imageId, String imageName, String imageCategory);

    /**
     * 查询当前用户的下载历史（分页，按下载时间倒序）
     */
    Page<DownloadRecord> queryMyDownloads(Long userId, int pageNum, int pageSize);
}
