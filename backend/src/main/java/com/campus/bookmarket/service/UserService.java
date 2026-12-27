package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.common.PageResult;
import com.campus.bookmarket.dto.*;
import com.campus.bookmarket.entity.LoginLog;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.mapper.LoginLogMapper;
import com.campus.bookmarket.mapper.ReviewMapper;
import com.campus.bookmarket.mapper.UserMapper;
import com.campus.bookmarket.security.JwtAuthenticationFilter;
import com.campus.bookmarket.security.JwtUtil;
import com.campus.bookmarket.util.IpUtil;
import com.campus.bookmarket.util.MaskUtil;
import com.campus.bookmarket.util.SafeText;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserMapper userMapper;
    private final LoginLogMapper loginLogMapper;
    private final ReviewMapper reviewMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final NotificationService notificationService;
    private final VerificationService verificationService;
    private final CreditService creditService;
    private final ConsentService consentService;
    private final ModerationService moderationService;
    private final FileStorageService fileStorageService;
    private final com.campus.bookmarket.websocket.ChatWebSocketHandler chatWebSocketHandler;

    @Value("${app.security.login-max-fail:5}")
    private int maxFail;

    @Value("${app.security.login-lock-seconds:300}")
    private int lockSeconds;

    /** 登录失败计数：username -> 失败信息 */
    private final Map<String, FailInfo> failMap = new ConcurrentHashMap<>();

    private static class FailInfo {
        int count;
        long firstFailAt;
        long lockUntil;
    }

    @Transactional
    public LoginResponse register(RegisterRequest req, String ip) {
        String username = req.getUsername().trim();
        if (!Boolean.TRUE.equals(req.getAcceptTerms())) {
            throw new BusinessException(400, "请先阅读并同意用户协议和隐私政策");
        }
        if (userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername, username)) > 0) {
            throw new BusinessException("用户名已存在");
        }
        if (StringUtils.hasText(req.getPhone())
                && userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getPhone, req.getPhone())) > 0) {
            throw new BusinessException("手机号已被注册");
        }
        if (!StringUtils.hasText(req.getPhone()) || !StringUtils.hasText(req.getSmsCode())) {
            throw new BusinessException("注册必须填写手机号并完成短信验证码校验");
        }
        verificationService.verifyCode(req.getPhone(), "register", req.getSmsCode());
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(req.getPassword()));
        user.setNickname(StringUtils.hasText(req.getNickname()) ? SafeText.clean(req.getNickname().trim()) : username);
        user.setPhone(req.getPhone());
        user.setEmail(req.getEmail());
        user.setRole("USER");
        user.setCreditScore(60);
        user.setStatus(1);
        user.setTokenVersion(0);
        user.setDeleted(0);
        userMapper.insert(user);
        consentService.recordOnRegister(user.getId(), ip, null);

        notificationService.create(user.getId(), "欢迎加入校园二手书平台",
                "完善个人资料并完成实名信息，可获得信用加分，快去发布第一本书吧。", "system", null);

        LoginResponse resp = new LoginResponse();
        resp.setToken(jwtUtil.generateToken(user.getId(), user.getRole(), user.getTokenVersion()));
        resp.setUser(selfVO(user));
        return resp;
    }

    public LoginResponse login(LoginRequest req, String ip) {
        String username = req.getUsername().trim();
        FailInfo info = failMap.get(username);
        long now = System.currentTimeMillis();
        if (info != null && info.lockUntil > now) {
            long remain = (info.lockUntil - now) / 1000;
            throw new BusinessException(429, "登录失败次数过多，账号已锁定，请 {0} 秒后重试", remain);
        }

        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (user == null || !passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            recordFail(username);
            writeLoginLog(null, username, ip, false, user == null ? "用户不存在" : "密码错误");
            throw new BusinessException("用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            writeLoginLog(user.getId(), username, ip, false, "账号已禁用");
            throw new BusinessException(403, "账号已被禁用，请联系管理员");
        }
        failMap.remove(username);
        writeLoginLog(user.getId(), username, ip, true, "登录成功");

        LoginResponse resp = new LoginResponse();
        resp.setToken(jwtUtil.generateToken(user.getId(), user.getRole(), user.getTokenVersion()));
        resp.setUser(selfVO(user));
        return resp;
    }

    private void recordFail(String username) {
        long now = System.currentTimeMillis();
        FailInfo info = failMap.computeIfAbsent(username, k -> new FailInfo());
        synchronized (info) {
            long window = 5 * 60 * 1000L;
            if (info.firstFailAt == 0 || now - info.firstFailAt > window) {
                info.count = 0;
                info.firstFailAt = now;
            }
            info.count++;
            if (info.count >= maxFail) {
                info.lockUntil = now + lockSeconds * 1000L;
                info.count = 0;
                info.firstFailAt = 0;
            }
        }
    }

    private void writeLoginLog(Long userId, String username, String ip, boolean success, String message) {
        try {
            LoginLog log = new LoginLog();
            log.setUserId(userId);
            log.setUsername(username);
            log.setIp(ip);
            log.setSuccess(success ? 1 : 0);
            log.setMessage(message);
            loginLogMapper.insert(log);
        } catch (Exception ignored) {
            // 日志失败不影响主流程
        }
    }

    public User getById(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        return user;
    }

    public UserVO me(Long userId) {
        return selfVO(getById(userId));
    }

    private UserVO selfVO(User user) {
        return UserVO.from(user);
    }

    public UserVO publicProfile(Long userId) {
        User user = getById(userId);
        UserVO vo = UserVO.from(user);
        vo.setPhone(MaskUtil.phone(user.getPhone()));
        vo.setEmail(MaskUtil.email(user.getEmail()));
        vo.setRealName(null);
        return vo;
    }

    public void updateProfile(Long userId, ProfileUpdateRequest req, String ip) {
        User user = getById(userId);
        if (StringUtils.hasText(req.getNickname())) {
            String nickname = SafeText.clean(req.getNickname().trim());
            ModerationService.Result moderation = moderationService.checkForReview(nickname);
            if (moderation.action() != ModerationService.Action.APPROVE) {
                throw new BusinessException(400, "昵称包含违规内容，请修改后再保存");
            }
            user.setNickname(nickname);
        }
        if (req.getAvatar() != null) {
            if (StringUtils.hasText(req.getAvatar())) {
                fileStorageService.requireApproved(userId, req.getAvatar());
                user.setAvatar(req.getAvatar());
                user.setAvatarModerationStatus("approved");
            } else {
                user.setAvatar(null);
                user.setAvatarModerationStatus("approved");
            }
        }
        if (req.getPhone() != null && !java.util.Objects.equals(req.getPhone(), user.getPhone())) {
            if (!StringUtils.hasText(req.getPhone()) || !StringUtils.hasText(req.getSmsCode())) {
                throw new BusinessException("换绑手机号必须通过短信验证码校验");
            }
            verificationService.verifyCode(req.getPhone(), "change_phone", req.getSmsCode());
            if (userMapper.selectCount(new LambdaQueryWrapper<User>()
                    .eq(User::getPhone, req.getPhone()).ne(User::getId, userId)) > 0) {
                throw new BusinessException("手机号已被其他账号使用");
            }
            user.setPhone(req.getPhone());
        }
        if (req.getEmail() != null) {
            user.setEmail(req.getEmail());
        }
        // 实名信息只能通过 /api/verification/real-name 走认证渠道写入，避免绕过实名校验
        userMapper.updateById(user);
        jwtAuthenticationFilter.evict(userId);
    }

    public void logout(Long userId) {
        userMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<User>()
                .eq(User::getId, userId)
                .setSql("token_version = token_version + 1"));
        jwtAuthenticationFilter.evict(userId);
        chatWebSocketHandler.closeUser(userId, "logout");
    }

    public LoginResponse changePassword(Long userId, PasswordChangeRequest req) {
        User user = getById(userId);
        if (!passwordEncoder.matches(req.getOldPassword(), user.getPassword())) {
            throw new BusinessException("原密码不正确");
        }
        if (passwordEncoder.matches(req.getNewPassword(), user.getPassword())) {
            throw new BusinessException("新密码不能与原密码相同");
        }
        user.setPassword(passwordEncoder.encode(req.getNewPassword()));
        user.setTokenVersion(user.getTokenVersion() + 1);
        userMapper.updateById(user);
        jwtAuthenticationFilter.evict(userId);
        // 改密后旧令牌立即失效，实时会话必须一并断开，客户端需用新令牌重连。
        chatWebSocketHandler.closeUser(userId, "password_changed");

        LoginResponse resp = new LoginResponse();
        resp.setToken(jwtUtil.generateToken(user.getId(), user.getRole(), user.getTokenVersion()));
        resp.setUser(selfVO(user));
        return resp;
    }

    /**
     * 信用分 = 60 + 好评率*30 + min(评价数*2,20) + 实名加分10 - 差评数*5，限制在 0-100。
     */
    public void recalcCredit(Long userId) {
        creditService.recalc(userId);
    }

    public PageResult<UserVO> adminList(int page, int size, String keyword) {
        LambdaQueryWrapper<User> qw = new LambdaQueryWrapper<User>().orderByDesc(User::getCreatedAt);
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(User::getUsername, keyword).or().like(User::getNickname, keyword)
                    .or().like(User::getPhone, keyword));
        }
        Page<User> p = userMapper.selectPage(new Page<>(page, size), qw);
        var list = p.getRecords().stream().map(u -> {
            UserVO vo = UserVO.from(u);
            vo.setPhone(MaskUtil.phone(u.getPhone()));
            vo.setEmail(MaskUtil.email(u.getEmail()));
            return vo;
        }).toList();
        return PageResult.of(list, p.getTotal(), page, size);
    }

    public void updateStatus(Long adminId, Long userId, int status) {
        if (adminId.equals(userId)) {
            throw new BusinessException("不允许禁用或启用自身账号");
        }
        User user = getById(userId);
        if ("ADMIN".equals(user.getRole())) {
            throw new BusinessException("不允许修改其他管理员状态");
        }
        user.setStatus(status);
        if (status == 0) {
            user.setTokenVersion(user.getTokenVersion() + 1);
        }
        userMapper.updateById(user);
        jwtAuthenticationFilter.evict(userId);
        if (status == 0) {
            chatWebSocketHandler.closeUser(userId, "account_disabled");
        }
        notificationService.create(userId, status == 1 ? "账号已恢复" : "账号已被禁用",
                status == 1 ? "你的账号已恢复正常使用。" : "你的账号因违规被管理员禁用，如有疑问请提交反馈。",
                "system", null);
    }

    public Map<String, Object> stats(Long userId) {
        User user = getById(userId);
        Map<String, Object> map = new java.util.LinkedHashMap<>();
        map.put("creditScore", user.getCreditScore());
        map.put("reviewCount", reviewMapper.creditStats(userId).getOrDefault("total", 0));
        map.put("avgRating", reviewMapper.creditStats(userId).getOrDefault("avgRating", BigDecimal.ZERO));
        map.put("registeredAt", user.getCreatedAt());
        map.put("lastLoginIp", IpUtil.getIpOrLocal());
        map.put("now", LocalDateTime.now());
        return map;
    }
}
