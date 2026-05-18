package com.campusbook.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusbook.common.BusinessException;
import com.campusbook.dto.LoginDTO;
import com.campusbook.dto.RegisterDTO;
import com.campusbook.entity.User;
import com.campusbook.mapper.UserMapper;
import com.campusbook.security.JwtUtil;
import com.campusbook.service.UserService;
import com.campusbook.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long LOCK_DURATION_SECONDS = 300;
    private static final Pattern STRONG_PASSWORD =
            Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,}$");
    private final ConcurrentHashMap<String, FailedAttempt> failedAttempts = new ConcurrentHashMap<>();

    private static class FailedAttempt {
        int count;
        Instant firstAttempt;
        FailedAttempt() { this.count = 1; this.firstAttempt = Instant.now(); }
    }

    @Override
    public UserVO register(RegisterDTO dto) {
        validatePasswordStrength(dto.getPassword());

        // Check username uniqueness
        User existUser = userMapper.findByUsername(dto.getUsername());
        if (existUser != null) {
            throw new BusinessException(400, "用户名已存在");
        }

        // Check phone uniqueness if provided
        if (dto.getPhone() != null && !dto.getPhone().isEmpty()) {
            LambdaQueryWrapper<User> phoneQuery = new LambdaQueryWrapper<User>()
                    .eq(User::getPhone, dto.getPhone());
            if (userMapper.selectCount(phoneQuery) > 0) {
                throw new BusinessException(400, "手机号已被注册");
            }
        }

        // Create user
        User user = new User();
        user.setUsername(dto.getUsername());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setNickname(dto.getNickname() != null ? dto.getNickname() : dto.getUsername());
        user.setPhone(dto.getPhone());
        user.setEmail(dto.getEmail());
        user.setCreditScore(60);
        user.setRole("USER");
        user.setStatus(1);

        userMapper.insert(user);

        return toUserVO(user);
    }

    @Override
    public Map<String, Object> login(LoginDTO dto) {
        String key = dto.getUsername().toLowerCase();

        // Cleanup stale entries periodically (approx every 100 logins)
        if (failedAttempts.size() > 1000) {
            long now = Instant.now().getEpochSecond();
            failedAttempts.entrySet().removeIf(e ->
                    now - e.getValue().firstAttempt.getEpochSecond() > LOCK_DURATION_SECONDS);
        }

        FailedAttempt attempt = failedAttempts.get(key);
        if (attempt != null) {
            long elapsed = Instant.now().getEpochSecond() - attempt.firstAttempt.getEpochSecond();
            if (elapsed > LOCK_DURATION_SECONDS) {
                failedAttempts.remove(key);
            } else if (attempt.count >= MAX_FAILED_ATTEMPTS) {
                long remainingMinutes = (LOCK_DURATION_SECONDS - elapsed + 59) / 60;
                throw new BusinessException(429,
                        "登录尝试过于频繁，请" + remainingMinutes + "分钟后重试");
            }
        }

        User user = userMapper.findByUsername(dto.getUsername());
        if (user == null || !passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            failedAttempts.merge(key, new FailedAttempt(), (oldVal, newVal) -> {
                oldVal.count++;
                return oldVal;
            });
            throw new BusinessException(400, "用户名或密码错误");
        }

        if (user.getStatus() == 0) {
            throw new BusinessException(403, "账号已被禁用，请联系管理员");
        }

        failedAttempts.remove(key);

        String token = jwtUtil.generateToken(user.getId(), user.getRole(), user.getTokenVersion());

        Map<String, Object> result = new HashMap<>();
        result.put("token", token);
        result.put("userInfo", toUserVO(user, false));
        return result;
    }

    @Override
    public UserVO getProfile(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        return toUserVO(user, false);
    }

    @Override
    public UserVO updateProfile(Long userId, User updateData) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }

        if (updateData.getNickname() != null) {
            user.setNickname(updateData.getNickname());
        }
        if (updateData.getPhone() != null) {
            if (!updateData.getPhone().matches("^1[3-9]\\d{9}$")) {
                throw new BusinessException(400, "手机号格式不正确");
            }
            LambdaQueryWrapper<User> phoneQuery = new LambdaQueryWrapper<User>()
                    .eq(User::getPhone, updateData.getPhone())
                    .ne(User::getId, userId);
            if (userMapper.selectCount(phoneQuery) > 0) {
                throw new BusinessException(400, "手机号已被其他用户使用");
            }
            user.setPhone(updateData.getPhone());
        }
        if (updateData.getEmail() != null) {
            if (!updateData.getEmail().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
                throw new BusinessException(400, "邮箱格式不正确");
            }
            user.setEmail(updateData.getEmail());
        }
        if (updateData.getAvatar() != null) {
            user.setAvatar(updateData.getAvatar());
        }
        if (updateData.getStudentId() != null) {
            user.setStudentId(updateData.getStudentId());
        }
        if (updateData.getRealName() != null) {
            user.setRealName(updateData.getRealName());
        }

        userMapper.updateById(user);

        return toUserVO(user, false);
    }

    @Override
    public void changePassword(Long userId, String oldPwd, String newPwd) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }

        if (!passwordEncoder.matches(oldPwd, user.getPassword())) {
            throw new BusinessException(400, "原密码错误");
        }
        validatePasswordStrength(newPwd);

        user.setPassword(passwordEncoder.encode(newPwd));
        user.setTokenVersion((user.getTokenVersion() != null ? user.getTokenVersion() : 0) + 1);
        userMapper.updateById(user);
    }

    private void validatePasswordStrength(String password) {
        if (password == null || !STRONG_PASSWORD.matcher(password).matches()) {
            throw new BusinessException(400, "密码长度至少8位，且需包含大小写字母和数字");
        }
    }

    private UserVO toUserVO(User user) {
        return toUserVO(user, true);
    }

    private UserVO toUserVO(User user, boolean mask) {
        UserVO vo = new UserVO();
        BeanUtils.copyProperties(user, vo);
        if (mask) {
            if (vo.getPhone() != null && vo.getPhone().length() > 7) {
                vo.setPhone(vo.getPhone().replaceAll("(\\d{3})\\d{4}(\\d{4})", "$1****$2"));
            }
            if (vo.getEmail() != null && vo.getEmail().contains("@")) {
                String[] parts = vo.getEmail().split("@");
                String name = parts[0];
                if (name.length() > 2) {
                    vo.setEmail(name.charAt(0) + "***" + name.charAt(name.length() - 1) + "@" + parts[1]);
                } else {
                    vo.setEmail(name.charAt(0) + "***@" + parts[1]);
                }
            }
        }
        return vo;
    }
}
