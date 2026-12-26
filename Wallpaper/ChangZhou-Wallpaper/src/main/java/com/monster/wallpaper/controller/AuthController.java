package com.monster.wallpaper.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.monster.wallpaper.common.Result;
import com.monster.wallpaper.dto.LoginDTO;
import com.monster.wallpaper.entity.User;
import com.monster.wallpaper.enums.VipPlan;
import com.monster.wallpaper.mapper.UserMapper;
import com.monster.wallpaper.service.PasswordService;
import com.monster.wallpaper.service.SecurityHelper;
import com.monster.wallpaper.service.VipService;
import com.monster.wallpaper.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 认证控制器：登录 / 注册 / 获取当前用户 / VIP 套餐开通
 */
@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final VipService vipService;
    private final PasswordService passwordService;
    private final SecurityHelper securityHelper;

    /**
     * 登录
     * POST /api/auth/login
     */
    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody @Valid LoginDTO dto) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getUsername, dto.getUsername());
        User user = userMapper.selectOne(wrapper);

        if (user == null || !passwordService.matches(dto.getPassword(), user.getPassword())) {
            return Result.fail(401, "用户名或密码错误");
        }

        String token = jwtUtil.generateToken(user.getId(), user.getUsername());
        Map<String, Object> result = new HashMap<>();
        result.put("token", token);
        result.put("userId", user.getId());
        result.put("username", user.getUsername());
        result.put("nickname", user.getNickname());
        result.put("balance", user.getBalance() == null ? BigDecimal.ZERO : user.getBalance());
        result.put("vipLevel", user.getVipLevel() == null ? 0 : user.getVipLevel());
        result.put("vipExpireTime", user.getVipExpireTime());
        return Result.success("登录成功", result);
    }

    /**
     * 注册（简化版：用户名+密码）
     * POST /api/auth/register
     */
    @PostMapping("/register")
    public Result<Map<String, Object>> register(@RequestBody @Valid LoginDTO dto) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getUsername, dto.getUsername());
        if (userMapper.selectCount(wrapper) > 0) {
            return Result.fail("用户名已存在");
        }

        User user = new User();
        user.setUsername(dto.getUsername());
        user.setPassword(passwordService.encode(dto.getPassword()));
        user.setNickname(dto.getUsername());
        user.setCreateTime(LocalDateTime.now());
        user.setBalance(BigDecimal.ZERO);
        user.setVipLevel(0);
        user.setVideoDownloadCount(0);
        userMapper.insert(user);

        String token = jwtUtil.generateToken(user.getId(), user.getUsername());
        Map<String, Object> result = new HashMap<>();
        result.put("token", token);
        result.put("userId", user.getId());
        result.put("username", user.getUsername());
        result.put("balance", BigDecimal.ZERO);
        result.put("vipLevel", 0);
        result.put("vipExpireTime", null);
        return Result.success("注册成功", result);
    }

    /**
     * 获取当前登录用户信息
     * GET /api/auth/me
     */
    @GetMapping("/me")
    public Result<Map<String, Object>> me(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        if (userId == null) {
            return Result.fail(401, "未登录");
        }
        User user = userMapper.selectById(userId);
        if (user == null) {
            return Result.fail(404, "用户不存在");
        }
        Map<String, Object> result = new HashMap<>();
        result.put("id", user.getId());
        result.put("username", user.getUsername());
        result.put("nickname", user.getNickname());
        result.put("createTime", user.getCreateTime());
        result.put("isEnabled", user.getIsEnabled());
        result.put("balance", user.getBalance() == null ? BigDecimal.ZERO : user.getBalance());
        result.putAll(vipService.buildVipStatus(user));
        return Result.success(result);
    }

    /**
     * 修改个人资料（昵称）
     * PUT /api/auth/profile
     */
    @PutMapping("/profile")
    public Result<Map<String, Object>> updateProfile(@RequestBody Map<String, String> body,
                                                      HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        if (userId == null) return Result.fail(401, "未登录");
        User user = userMapper.selectById(userId);
        if (user == null) return Result.fail(404, "用户不存在");
        String nickname = body.get("nickname");
        if (!StringUtils.hasText(nickname)) return Result.fail(400, "昵称不能为空");

        User update = new User();
        update.setId(userId);
        update.setNickname(nickname.trim());
        userMapper.updateById(update);

        Map<String, Object> result = new HashMap<>();
        result.put("id", userId);
        result.put("username", user.getUsername());
        result.put("nickname", nickname.trim());
        result.put("createTime", user.getCreateTime());
        return Result.success("修改成功", result);
    }

    /**
     * 修改密码
     * PUT /api/auth/password
     */
    @PutMapping("/password")
    public Result<Void> updatePassword(@RequestBody Map<String, String> body,
                                        HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        if (userId == null) return Result.fail(401, "未登录");
        User user = userMapper.selectById(userId);
        if (user == null) return Result.fail(404, "用户不存在");
        String oldPassword = body.get("oldPassword");
        String newPassword = body.get("newPassword");
        if (!StringUtils.hasText(oldPassword) || !StringUtils.hasText(newPassword)) {
            return Result.fail(400, "原密码和新密码不能为空");
        }
        if (!passwordService.matches(oldPassword, user.getPassword())) return Result.fail(400, "原密码不正确");
        if (newPassword.length() < 6) return Result.fail(400, "新密码长度不能少于6位");

        User update = new User();
        update.setId(userId);
        update.setPassword(passwordService.encode(newPassword));
        userMapper.updateById(update);
        return Result.success("密码修改成功", null);
    }

    /**
     * 管理员重置用户密码（开发用）
     * POST /api/auth/reset-password
     */
    @PostMapping("/reset-password")
    public Result<Void> resetPassword(@RequestBody Map<String, String> body) {
        String username = body.get("username");
        String newPassword = body.get("newPassword");
        if (!StringUtils.hasText(username) || !StringUtils.hasText(newPassword)) {
            return Result.fail(400, "用户名和新密码不能为空");
        }
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getUsername, username);
        User user = userMapper.selectOne(wrapper);
        if (user == null) {
            return Result.fail(404, "用户不存在");
        }
        user.setPassword(passwordService.encode(newPassword));
        userMapper.updateById(user);
        return Result.success("密码重置成功", null);
    }

    // ==================== VIP 相关 ====================

    /**
     * 获取 VIP 套餐信息（全部套餐 + 当前用户状态）
     * GET /api/auth/vip-info
     */
    @GetMapping("/vip-info")
    public Result<Map<String, Object>> vipInfo(HttpServletRequest request) {
        Map<String, Object> data = new HashMap<>();
        // 套餐列表（按等级升序）
        List<Map<String, Object>> plans = VipPlan.all().stream()
                .map(VipPlan::toInfoMap)
                .collect(Collectors.toList());
        data.put("plans", plans);

        Long userId = securityHelper.getLoggedInUserId(request);
        BigDecimal balance = BigDecimal.ZERO;
        if (userId != null) {
            User user = userMapper.selectById(userId);
            if (user != null) {
                balance = user.getBalance() == null ? BigDecimal.ZERO : user.getBalance();
                data.putAll(vipService.buildVipStatus(user));
            } else {
                data.putAll(vipService.buildVipStatus(null));
            }
        } else {
            data.putAll(vipService.buildVipStatus(null));
        }
        data.put("balance", balance);
        data.put("loggedIn", userId != null ? 1 : 0);
        return Result.success(data);
    }

    /**
     * 开通 VIP 套餐（余额支付）
     * POST /api/auth/unlock-vip
     * body: { "level": 1 }   1黄金月卡/2铂金季卡/3钻石年卡/4至尊永久
     */
    @PostMapping("/unlock-vip")
    @Transactional(rollbackFor = Exception.class)
    public Result<Map<String, Object>> unlockVip(@RequestBody Map<String, Object> body,
                                                   HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        if (userId == null) return Result.fail(401, "未登录");
        if (body == null || body.get("level") == null) {
            return Result.fail(400, "请选择要开通的套餐");
        }
        int level;
        try {
            level = Integer.parseInt(body.get("level").toString());
        } catch (NumberFormatException e) {
            return Result.fail(400, "套餐格式错误");
        }
        VipPlan plan = VipPlan.ofLevel(level);
        if (plan == null) return Result.fail(400, "无效的套餐等级");

        try {
            User updated = vipService.unlockVip(userId, level);
            Map<String, Object> data = new HashMap<>();
            data.put("balance", updated.getBalance() == null ? BigDecimal.ZERO : updated.getBalance());
            data.putAll(vipService.buildVipStatus(updated));
            return Result.success("开通「" + plan.getName() + "」成功", data);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return Result.fail(400, e.getMessage());
        } catch (Exception e) {
            log.error("开通 VIP 失败", e);
            return Result.fail("开通失败：" + e.getMessage());
        }
    }

    /**
     * 余额充值（模拟支付，演示用）
     * POST /api/auth/recharge
     * body: { "amount": 50.00 }
     */
    @PostMapping("/recharge")
    @Transactional(rollbackFor = Exception.class)
    public Result<Map<String, Object>> recharge(@RequestBody Map<String, Object> body,
                                                  HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        if (userId == null) return Result.fail(401, "未登录");
        if (body == null || body.get("amount") == null) return Result.fail(400, "充值金额不能为空");
        BigDecimal amount;
        try {
            amount = new BigDecimal(body.get("amount").toString());
        } catch (NumberFormatException e) {
            return Result.fail(400, "充值金额格式错误");
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) return Result.fail(400, "充值金额必须大于0");
        if (amount.compareTo(new BigDecimal("10000")) > 0) return Result.fail(400, "单次充值金额不能超过 10000 元");

        User user = userMapper.selectById(userId);
        if (user == null) return Result.fail(404, "用户不存在");
        BigDecimal newBalance = (user.getBalance() == null ? BigDecimal.ZERO : user.getBalance()).add(amount);
        User update = new User();
        update.setId(userId);
        update.setBalance(newBalance);
        userMapper.updateById(update);
        log.info("用户 {} 充值 {} 元，最新余额 {}", userId, amount, newBalance);

        Map<String, Object> data = new HashMap<>();
        data.put("balance", newBalance);
        data.put("rechargeAmount", amount);
        return Result.success("充值成功", data);
    }
}
