package com.campus.bookmarket;

import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.dto.ConsentRequest;
import com.campus.bookmarket.dto.DeleteAccountRequest;
import com.campus.bookmarket.dto.RealNameRequest;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.service.PrivacyService;
import com.campus.bookmarket.service.VerificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VerificationPrivacyTest extends IntegrationTestSupport {

    @Autowired
    private VerificationService verificationService;
    @Autowired
    private PrivacyService privacyService;

    @Test
    void realNameVerificationMasksSensitiveDataAndMarksUserVerified() {
        User user = newUser("USER");
        verificationService.sendSms(user.getPhone(), "realname", "127.0.0.1");

        RealNameRequest req = new RealNameRequest();
        req.setRealName("张三");
        req.setIdNo("310101199001011234");
        req.setPhone(user.getPhone());
        req.setSmsCode("123456");
        Map<String, Object> status = verificationService.submitRealName(user.getId(), req);

        assertThat(status.get("status")).isEqualTo("verified");
        assertThat(status.get("idNo")).isEqualTo("310101********1234");
        assertThat(status.get("realName")).isEqualTo("张*");
        User reloaded = userMapper.selectById(user.getId());
        assertThat(reloaded.getRealNameStatus()).isEqualTo("verified");
        assertThat(reloaded.getRealName()).isEqualTo("张三");
        assertThat(reloaded.getCreditScore()).isGreaterThan(60);
    }

    @Test
    void rejectedIdentityIsRecordedWithoutVerifyingUser() {
        User user = newUser("USER");
        verificationService.sendSms(user.getPhone(), "realname", "127.0.0.1");

        RealNameRequest req = new RealNameRequest();
        req.setRealName("拒绝测试");
        req.setIdNo("310101199001019999");
        req.setPhone(user.getPhone());
        req.setSmsCode("123456");
        Map<String, Object> status = verificationService.submitRealName(user.getId(), req);

        assertThat(status.get("status")).isEqualTo("rejected");
        assertThat(status.get("rejectReason")).isNotNull();
        assertThat(userMapper.selectById(user.getId()).getRealNameStatus()).isEqualTo("rejected");
    }

    @Test
    void sameIdCardCannotVerifyTwoAccounts() {
        User first = newUser("USER");
        verificationService.sendSms(first.getPhone(), "realname", "127.0.0.1");
        RealNameRequest req = new RealNameRequest();
        req.setRealName("李四");
        req.setIdNo("310101199202022345");
        req.setPhone(first.getPhone());
        req.setSmsCode("123456");
        verificationService.submitRealName(first.getId(), req);

        User second = newUser("USER");
        verificationService.sendSms(second.getPhone(), "realname", "127.0.0.1");
        RealNameRequest secondReq = new RealNameRequest();
        secondReq.setRealName("李四");
        secondReq.setIdNo("310101199202022345");
        secondReq.setPhone(second.getPhone());
        secondReq.setSmsCode("123456");

        assertThatThrownBy(() -> verificationService.submitRealName(second.getId(), secondReq))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("该证件已绑定其他账号");
    }

    @Test
    void smsCodeCannotBeReusedAndRespectsInterval() {
        User user = newUser("USER");
        verificationService.sendSms(user.getPhone(), "realname", "127.0.0.1");
        assertThatThrownBy(() -> verificationService.sendSms(user.getPhone(), "realname", "127.0.0.1"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("过于频繁");

        verificationService.verifyCode(user.getPhone(), "realname", "123456");
        assertThatThrownBy(() -> verificationService.verifyCode(user.getPhone(), "realname", "123456"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("请先获取验证码");
    }

    @Test
    void privacyExportAndAccountDeletionAnonymizeUser() throws Exception {
        User user = newUser("USER");
        ConsentRequest consent = new ConsentRequest();
        consent.setPolicyType("privacy");
        consent.setPolicyVersion("2026-01");
        consent.setAccept(true);
        privacyService.recordConsent(user.getId(), consent, "127.0.0.1", "JUnit");

        Map<String, Object> exportTask = privacyService.createExport(user.getId());
        Long requestId = ((Number) exportTask.get("id")).longValue();
        Map<String, Object> status = awaitExport(user.getId(), requestId);
        assertThat(status.get("status")).isEqualTo("completed");
        String payload = privacyService.downloadExport(user.getId(), requestId);
        Map<String, Object> export = json.readValue(payload, Map.class);
        assertThat(export).containsKeys("account", "addresses", "orders", "consents", "payments",
                "books", "favorites", "notifications", "refunds", "shipments", "loginLogs");
        assertThat(((Map<?, ?>) export.get("account")).get("username")).isEqualTo(user.getUsername());
        assertThat(privacyService.consents(user.getId())).hasSize(1);

        DeleteAccountRequest deleteReq = new DeleteAccountRequest();
        deleteReq.setPassword("Student@123");
        deleteReq.setReason("测试注销");
        privacyService.deleteAccount(user.getId(), deleteReq);

        assertThat(userMapper.selectById(user.getId())).isNull();
        Integer rows = jdbc.queryForObject("SELECT COUNT(*) FROM user WHERE id = ? AND deleted = 1 "
                + "AND nickname = '已注销用户' AND phone IS NULL", Integer.class, user.getId());
        assertThat(rows).isEqualTo(1);
        assertThat(privacyService.requests(user.getId())).isNotEmpty();
    }

    @Test
    void deletingAccountWithWrongPasswordFails() {
        User user = newUser("USER");
        DeleteAccountRequest req = new DeleteAccountRequest();
        req.setPassword("wrong-password");
        assertThatThrownBy(() -> privacyService.deleteAccount(user.getId(), req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("密码不正确");
    }

    private Map<String, Object> awaitExport(Long userId, Long requestId) {
        for (int i = 0; i < 100; i++) {
            Map<String, Object> status = privacyService.exportStatus(userId, requestId);
            if ("completed".equals(status.get("status")) || "failed".equals(status.get("status"))) {
                return status;
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return privacyService.exportStatus(userId, requestId);
    }
}
