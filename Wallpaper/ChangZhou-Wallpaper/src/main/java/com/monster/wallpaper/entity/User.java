package com.monster.wallpaper.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 用户实体
 */
@Data
@TableName("user")
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户名 */
    private String username;

    /** 密码（BCrypt 加密存储） */
    private String password;

    /** 昵称 */
    private String nickname;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 是否启用：1启用 0禁用（配合全局逻辑删除） */
    private Integer isEnabled;

    /** 账户余额（元） */
    private BigDecimal balance;

    /** VIP 等级：0非VIP / 1黄金月卡 / 2铂金季卡 / 3钻石年卡 / 4至尊永久 */
    private Integer vipLevel;

    /** VIP 到期时间（null 表示永久或非VIP） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime vipExpireTime;

    /** 今日视频下载次数（每日自动重置） */
    private Integer videoDownloadCount;

    /** 今日视频下载计数日期（用于跨天重置） */
    private LocalDate videoDownloadDate;
}
