package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.bookmarket.channel.identity.IdentityGateway;
import com.campus.bookmarket.channel.sms.SmsGateway;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.dto.RealNameRequest;
import com.campus.bookmarket.entity.RealNameVerification;
import com.campus.bookmarket.entity.SmsCode;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.mapper.RealNameVerificationMapper;
import com.campus.bookmarket.mapper.SmsCodeMapper;
import com.campus.bookmarket.mapper.UserMapper;
import com.campus.bookmarket.security.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class VerificationService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final java.util.Set<String> SCENES = java.util.Set.of(
            "register", "login", "realname", "change_phone", "reset");

    private final SmsCodeMapper smsCodeMapper;
    private final RealNameVerificationMapper realNameMapper;
    private final UserMapper userMapper;
    private final org.springframework.beans.factory.ObjectProvider<SmsGateway> smsProvider;
    private final org.springframework.beans.factory.ObjectProvider<IdentityGateway> identityProvider;
    private final CreditService creditService;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Value("${app.verification.sms-interval-seconds:60}")
    private long smsIntervalSeconds;

    @Value("${app.verification.sms-daily-limit:10}")
    private long smsDailyLimit;

    @Value("${app.verification.sms-ttl-seconds:300}")
    private long smsTtlSeconds;

    @Value("${app.verification.sms-max-attempts:5}")
    private int smsMaxAttempts;

    @Value("${app.verification.sms-ip-hourly-limit:30}")
    private int smsIpHourlyLimit;

    /** 单实例内按 IP 限流；多实例部署时应改为 Redis 计数 */
    private final Map<String, long[]> ipWindow = new java.util.concurrent.ConcurrentHashMap<>();

    @Value("${app.channel.sms.mock.fixed-code:}")
    private String fixedCode;

    @Value("${app.privacy.id-hmac-secret:}")
    private String idHmacSecret;

    @Transactional
    public void sendSms(String phone, String scene, String ip) {
        if (!SCENES.contains(scene)) {
            throw new BusinessException(400, "不支持的验证码场景");
        }
        SmsGateway smsGateway = smsProvider.getIfAvailable();
        if (smsGateway == null) {
            throw new BusinessException(503, "未配置短信渠道适配器，请检查 SMS_PROVIDER 与 CHANNEL_MODE");
        }
        checkIpQuota(ip);
        LocalDateTime now = LocalDateTime.now();
        SmsCode last = smsCodeMapper.selectOne(new LambdaQueryWrapper<SmsCode>()
                .eq(SmsCode::getPhone, phone).eq(SmsCode::getScene, scene)
                .orderByDesc(SmsCode::getId).last("LIMIT 1"));
        if (last != null && last.getCreatedAt() != null
                && last.getCreatedAt().plusSeconds(smsIntervalSeconds).isAfter(now)) {
            throw new BusinessException(429, "验证码发送过于频繁，请稍后再试");
        }
        long todayCount = smsCodeMapper.selectCount(new LambdaQueryWrapper<SmsCode>()
                .eq(SmsCode::getPhone, phone)
                .ge(SmsCode::getCreatedAt, LocalDate.now().atStartOfDay()));
        if (todayCount >= smsDailyLimit) {
            throw new BusinessException(429, "该手机号今日验证码发送次数已达上限");
        }
        String code = StringUtils.hasText(fixedCode) ? fixedCode : String.format("%06d", RANDOM.nextInt(1_000_000));

        SmsCode record = new SmsCode();
        record.setPhone(phone);
        record.setScene(scene);
        record.setCodeHash(sha256(code));
        record.setExpiresAt(now.plusSeconds(smsTtlSeconds));
        record.setUsed(0);
        record.setAttempts(0);
        record.setRequestIp(ip);
        smsCodeMapper.insert(record);

        SmsGateway.SmsSendResult result = smsGateway.send(
                new SmsGateway.SmsMessage(phone, scene, code, "SMS_" + scene.toUpperCase()));
        if (!result.success()) {
            throw new BusinessException(500, "短信发送失败，请稍后再试");
        }
        log.info("sms_code_sent phone={} scene={} providerMsgId={}", maskPhone(phone), scene,
                result.providerMessageId());
    }

    /** 原子消费验证码：并发下只有一次成功，失败尝试次数也原子递增。 */
    @Transactional
    public void verifyCode(String phone, String scene, String code) {
        SmsCode record = smsCodeMapper.selectOne(new LambdaQueryWrapper<SmsCode>()
                .eq(SmsCode::getPhone, phone).eq(SmsCode::getScene, scene)
                .eq(SmsCode::getUsed, 0)
                .orderByDesc(SmsCode::getId).last("LIMIT 1"));
        if (record == null) {
            throw new BusinessException(400, "请先获取验证码");
        }
        if (record.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BusinessException(400, "验证码已过期，请重新获取");
        }
        if (record.getAttempts() >= smsMaxAttempts) {
            throw new BusinessException(429, "验证码尝试次数过多，请重新获取");
        }
        if (!MessageDigest.isEqual(sha256(code).getBytes(StandardCharsets.UTF_8),
                record.getCodeHash().getBytes(StandardCharsets.UTF_8))) {
            smsCodeMapper.incrementAttempts(record.getId(), smsMaxAttempts);
            throw new BusinessException(400, "验证码不正确");
        }
        if (smsCodeMapper.consume(record.getId()) == 0) {
            throw new BusinessException(400, "验证码已使用，请重新获取");
        }
    }

    @Transactional
    public Map<String, Object> submitRealName(Long userId, RealNameRequest req) {
        verifyCode(req.getPhone(), "realname", req.getSmsCode());
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        if (StringUtils.hasText(user.getPhone()) && !user.getPhone().equals(req.getPhone())) {
            throw new BusinessException("手机号与账号绑定手机号不一致");
        }
        IdentityGateway identityGateway = identityProvider.getIfAvailable();
        if (identityGateway == null) {
            throw new BusinessException(503, "未配置实名认证渠道适配器，请检查 REALNAME_PROVIDER");
        }
        if (!StringUtils.hasText(idHmacSecret)) {
            throw new BusinessException(503, "服务端未配置身份证 HMAC 密钥（ID_HMAC_SECRET）");
        }
        String idHmac = hmacId(req.getIdNo().toUpperCase());
        long bound = realNameMapper.selectCount(new LambdaQueryWrapper<RealNameVerification>()
                .eq(RealNameVerification::getIdNoHmac, idHmac)
                .eq(RealNameVerification::getStatus, "verified")
                .ne(RealNameVerification::getUserId, userId));
        if (bound > 0) {
            throw new BusinessException(409, "该证件已绑定其他账号");
        }

        IdentityGateway.VerifyResult result = identityGateway.verify(
                new IdentityGateway.VerifyCommand(userId, req.getRealName(), req.getIdNo()));
        if (result.passed()) {
            // 同一证件只保留一条有效 HMAC：先释放本人历史记录，重新认证可覆盖旧数据。
            realNameMapper.update(null, new LambdaUpdateWrapper<RealNameVerification>()
                    .eq(RealNameVerification::getUserId, userId)
                    .isNotNull(RealNameVerification::getIdNoHmac)
                    .set(RealNameVerification::getIdNoHmac, null)
                    .set(RealNameVerification::getStatus, "superseded"));
        }
        RealNameVerification record = new RealNameVerification();
        record.setUserId(userId);
        record.setRealName(req.getRealName());
        record.setIdNoMasked(maskIdNo(req.getIdNo()));
        // 历史 SHA-256 列留空，仅新数据写 HMAC，避免无盐摘要继续扩散；未通过时不落任何摘要。
        record.setIdNoHash(null);
        record.setIdNoHmac(result.passed() ? idHmac : null);
        record.setStatus(result.passed() ? "verified" : "rejected");
        record.setChannel(identityGateway.provider());
        record.setProviderRefNo(result.referenceNo());
        record.setRejectReason(result.passed() ? null : result.message());
        record.setVerifiedAt(result.passed() ? LocalDateTime.now() : null);
        try {
            realNameMapper.insert(record);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            // 唯一索引兜底并发认证：同一证件只能绑定一个账号。
            throw new BusinessException(409, "该证件已绑定其他账号");
        }

        user.setRealNameStatus(record.getStatus());
        if (result.passed()) {
            user.setRealName(req.getRealName());
            user.setRealNameVerifiedAt(LocalDateTime.now());
            if (!StringUtils.hasText(user.getPhone())) {
                user.setPhone(req.getPhone());
            }
        }
        userMapper.updateById(user);
        jwtAuthenticationFilter.evict(userId);
        if (result.passed()) {
            creditService.recalc(userId);
            log.info("real_name_verified userId={} channel={}", userId, identityGateway.provider());
        } else {
            log.info("real_name_rejected userId={} reason={}", userId, result.message());
        }
        return status(userId);
    }

    public Map<String, Object> status(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        RealNameVerification latest = realNameMapper.selectOne(new LambdaQueryWrapper<RealNameVerification>()
                .eq(RealNameVerification::getUserId, userId).orderByDesc(RealNameVerification::getId).last("LIMIT 1"));
        // 历史实名缺少 HMAC 时视为未认证，必须重新认证后才能继续使用相关能力。
        boolean reverifyRequired = latest != null && "verified".equals(latest.getStatus())
                && !StringUtils.hasText(latest.getIdNoHmac());
        String status = reverifyRequired ? "unverified"
                : (user.getRealNameStatus() == null ? "unverified" : user.getRealNameStatus());
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("status", status);
        map.put("reverifyRequired", reverifyRequired);
        map.put("realName", latest == null ? null : maskName(latest.getRealName()));
        map.put("idNo", latest == null ? null : latest.getIdNoMasked());
        map.put("channel", latest == null ? null : latest.getChannel());
        map.put("verifiedAt", user.getRealNameVerifiedAt());
        map.put("rejectReason", latest == null ? null : latest.getRejectReason());
        return map;
    }

    private void checkIpQuota(String ip) {
        if (ip == null || ip.isBlank()) {
            return;
        }
        long now = System.currentTimeMillis();
        long[] window = ipWindow.computeIfAbsent(ip, k -> new long[]{now, 0});
        synchronized (window) {
            if (now - window[0] > 3_600_000L) {
                window[0] = now;
                window[1] = 0;
            }
            if (++window[1] > smsIpHourlyLimit) {
                throw new BusinessException(429, "当前网络请求验证码过于频繁，请稍后再试");
            }
        }
        if (ipWindow.size() > 10_000) {
            ipWindow.entrySet().removeIf(e -> now - e.getValue()[0] > 3_600_000L);
        }
    }

    private String maskName(String name) {
        if (name == null || name.isEmpty()) {
            return name;
        }
        return name.charAt(0) + "*".repeat(Math.max(1, name.length() - 1));
    }

    private String maskIdNo(String idNo) {
        return idNo.substring(0, 6) + "********" + idNo.substring(idNo.length() - 4);
    }

    private String maskPhone(String phone) {
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    private String sha256(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }

    /** 身份证号 HMAC-SHA256，服务端 salt 不落库、不进日志。 */
    private String hmacId(String idNo) {
        try {
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            mac.init(new javax.crypto.spec.SecretKeySpec(
                    idHmacSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(idNo.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("身份证 HMAC 计算失败", e);
        }
    }
}
