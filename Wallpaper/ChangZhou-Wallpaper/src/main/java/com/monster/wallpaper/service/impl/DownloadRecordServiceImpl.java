package com.monster.wallpaper.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.monster.wallpaper.entity.DownloadRecord;
import com.monster.wallpaper.mapper.DownloadRecordMapper;
import com.monster.wallpaper.service.DownloadRecordService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 下载记录服务实现
 */
@Service
public class DownloadRecordServiceImpl extends ServiceImpl<DownloadRecordMapper, DownloadRecord>
        implements DownloadRecordService {

    @Override
    public void recordDownload(Long userId, Long imageId, String imageName, String imageCategory) {
        if (userId == null) return;
        DownloadRecord record = new DownloadRecord();
        record.setUserId(userId);
        record.setImageId(imageId);
        record.setImageName(imageName);
        record.setImageCategory(imageCategory);
        record.setDownloadTime(LocalDateTime.now());
        save(record);
    }

    @Override
    public Page<DownloadRecord> queryMyDownloads(Long userId, int pageNum, int pageSize) {
        Page<DownloadRecord> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<DownloadRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DownloadRecord::getUserId, userId)
                .orderByDesc(DownloadRecord::getDownloadTime);
        return page(page, wrapper);
    }
}
