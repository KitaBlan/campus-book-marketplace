package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.dto.ConsentRequest;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.entity.UserConsent;
import com.campus.bookmarket.mapper.UserConsentMapper;
import com.campus.bookmarket.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 隐私同意：服务端决定政策版本，客户端上报的版本不参与判定；
 * 撤回或版本升级后，非只读接口由 ConsentInterceptor 拦截。
 */
@Service
@RequiredArgsConstructor
public class ConsentService {

    private final UserConsentMapper consentMapper;
    private final UserMapper userMapper;

    @Value("${app.privacy.policy-version:2026-01}")
    private String policyVersion;

    @Transactional
    public void record(Long userId, ConsentRequest req, String ip, String userAgent) {
        insert(userId, req.getPolicyType(), Boolean.TRUE.equals(req.getAccept()), ip, userAgent);
        if ("privacy".equals(req.getPolicyType())) {
            userMapper.update(null, new LambdaUpdateWrapper<User>()
                    .eq(User::getId, userId)
                    .set(User::getPrivacyConsentVersion, Boolean.TRUE.equals(req.getAccept()) ? policyVersion : null));
        } else if ("terms".equals(req.getPolicyType())) {
            userMapper.update(null, new LambdaUpdateWrapper<User>()
                    .eq(User::getId, userId)
                    .set(User::getTermsConsentVersion, Boolean.TRUE.equals(req.getAccept()) ? policyVersion : null));
        }
    }

    /** 注册勾选同意后由服务端落一条当前版本记录。 */
    @Transactional
    public void recordOnRegister(Long userId, String ip, String userAgent) {
        insert(userId, "privacy", true, ip, userAgent);
        insert(userId, "terms", true, ip, userAgent);
        userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getId, userId)
                .set(User::getPrivacyConsentVersion, policyVersion)
                .set(User::getTermsConsentVersion, policyVersion));
    }

    private void insert(Long userId, String type, boolean accept, String ip, String userAgent) {
        UserConsent consent = new UserConsent();
        consent.setUserId(userId);
        consent.setPolicyType(type);
        consent.setPolicyVersion(policyVersion);
        consent.setAction(accept ? "accept" : "withdraw");
        consent.setIp(ip);
        consent.setUserAgent(userAgent == null ? null
                : userAgent.substring(0, Math.min(userAgent.length(), 250)));
        consentMapper.insert(consent);
    }

    public List<UserConsent> list(Long userId) {
        return consentMapper.selectList(new LambdaQueryWrapper<UserConsent>()
                .eq(UserConsent::getUserId, userId).orderByDesc(UserConsent::getId));
    }

    public Map<String, Object> status(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        UserConsent privacy = latest(userId, "privacy");
        UserConsent terms = latest(userId, "terms");
        boolean withdrawn = isWithdrawn(privacy) || isWithdrawn(terms);
        boolean outdated = isOutdated(privacy) || isOutdated(terms);
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("policyVersion", policyVersion);
        map.put("privacyVersion", user.getPrivacyConsentVersion());
        map.put("termsVersion", user.getTermsConsentVersion());
        map.put("withdrawn", withdrawn);
        map.put("needsReconsent", withdrawn || outdated);
        map.put("privacyAction", privacy == null ? null : privacy.getAction());
        map.put("termsAction", terms == null ? null : terms.getAction());
        return map;
    }

    /** 撤回后或政策版本升级且已有历史同意时，限制写操作。 */
    public void requireActive(Long userId) {
        UserConsent privacy = latest(userId, "privacy");
        UserConsent terms = latest(userId, "terms");
        if (isWithdrawn(privacy) || isWithdrawn(terms)) {
            throw new BusinessException(403, "你已撤回隐私政策/服务条款同意，请先在个人中心重新同意后再使用该功能");
        }
        if (isOutdated(privacy) || isOutdated(terms)) {
            throw new BusinessException(403, "隐私政策已更新，请先在个人中心重新同意后再使用该功能");
        }
    }

    private UserConsent latest(Long userId, String type) {
        return consentMapper.selectOne(new LambdaQueryWrapper<UserConsent>()
                .eq(UserConsent::getUserId, userId).eq(UserConsent::getPolicyType, type)
                .orderByDesc(UserConsent::getId).last("LIMIT 1"));
    }

    private boolean isWithdrawn(UserConsent consent) {
        return consent != null && "withdraw".equals(consent.getAction());
    }

    private boolean isOutdated(UserConsent consent) {
        return consent != null && "accept".equals(consent.getAction())
                && !policyVersion.equals(consent.getPolicyVersion());
    }
}
