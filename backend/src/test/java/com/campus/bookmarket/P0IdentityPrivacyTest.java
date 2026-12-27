package com.campus.bookmarket;

import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.dto.*;
import com.campus.bookmarket.entity.Book;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.entity.UserConsent;
import com.campus.bookmarket.mapper.BookMapper;
import com.campus.bookmarket.mapper.OrdersMapper;
import com.campus.bookmarket.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** P0-06/07/08/09/10/11：短信、手机号唯一、同意撤回、注销清理、异步导出。 */
class P0IdentityPrivacyTest extends IntegrationTestSupport {

    @Autowired
    private VerificationService verificationService;
    @Autowired
    private UserService userService;
    @Autowired
    private ConsentService consentService;
    @Autowired
    private PrivacyService privacyService;
    @Autowired
    private AddressService addressService;
    @Autowired
    private OrderService orderService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private OrdersMapper ordersMapper;
    @Autowired
    private BookMapper bookMapper;

    @Test
    void registrationRequiresSmsCodeAndCodeCanOnlyBeUsedOnce() throws Exception {
        String phone = uniquePhone();
        mvc.perform(post("/api/verification/sms").contentType(APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("phone", phone, "scene", "register"))))
                .andExpect(status().isOk());

        String base = "{\"username\":\"" + unique("reg") + "\",\"password\":\"Student@123\","
                + "\"nickname\":\"注册用户\",\"phone\":\"" + phone + "\",\"acceptTerms\":true";
        mvc.perform(post("/api/user/register").contentType(APPLICATION_JSON)
                        .content(base + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("验证码")));

        mvc.perform(post("/api/user/register").contentType(APPLICATION_JSON)
                        .content(base + ",\"smsCode\":\"999999\"}"))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/user/register").contentType(APPLICATION_JSON)
                        .content(base + ",\"smsCode\":\"123456\"}"))
                .andExpect(status().isOk());

        assertThatThrownBy(() -> verificationService.verifyCode(phone, "register", "123456"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("请先获取验证码");
    }

    @Test
    void registrationRequiresExplicitTermsConsent() throws Exception {
        String phone = uniquePhone();
        mvc.perform(post("/api/verification/sms").contentType(APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("phone", phone, "scene", "register"))))
                .andExpect(status().isOk());
        String body = "{\"username\":\"" + unique("reg") + "\",\"password\":\"Student@123\","
                + "\"nickname\":\"注册用户\",\"phone\":\"" + phone + "\",\"smsCode\":\"123456\"}";
        mvc.perform(post("/api/user/register").contentType(APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("同意")));
    }

    @Test
    void duplicatePhoneIsRejectedByServiceAndUniqueIndex() {
        User first = newUser("USER");
        jdbc.update("UPDATE user SET phone = ? WHERE id = ?", "13900001111", first.getId());

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO user(username,password,nickname,phone,role,status,credit_score,real_name_status,token_version,deleted) "
                        + "VALUES(?,?,?,?,?,?,?,?,?,?)",
                unique("dup"), passwordEncoder.encode("Student@123"), "重复", "13900001111",
                "USER", 1, 60, "unverified", 0, 0))
                .isInstanceOf(org.springframework.dao.DuplicateKeyException.class);
    }

    @Test
    void consentUsesServerPolicyVersionAndWithdrawBlocksWrites() throws Exception {
        User user = newUser("USER");
        ConsentRequest consent = new ConsentRequest();
        consent.setPolicyType("privacy");
        consent.setPolicyVersion("1999-01");
        consent.setAccept(true);
        privacyService.recordConsent(user.getId(), consent, "127.0.0.1", "JUnit");

        List<UserConsent> rows = privacyService.consents(user.getId());
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getPolicyVersion()).isEqualTo("2026-01");
        assertThat(privacyService.consentStatus(user.getId()).get("needsReconsent")).isEqualTo(false);

        ConsentRequest withdraw = new ConsentRequest();
        withdraw.setPolicyType("privacy");
        withdraw.setAccept(false);
        privacyService.recordConsent(user.getId(), withdraw, "127.0.0.1", "JUnit");
        assertThat(privacyService.consentStatus(user.getId()).get("withdrawn")).isEqualTo(true);

        String body = "{\"receiver\":\"张同学\",\"phone\":\"13800001111\",\"region\":\"上海市\",\"detail\":\"1号楼\"}";
        mvc.perform(post("/api/addresses").header("Authorization", "Bearer " + token(user))
                        .contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("撤回")));
    }

    @Test
    void policyUpgradeRequiresReconsent() {
        User user = newUser("USER");
        jdbc.update("INSERT INTO user_consent(user_id,policy_type,policy_version,action,created_at) "
                + "VALUES(?,?,?,?,NOW())", user.getId(), "privacy", "2025-01", "accept");
        jdbc.update("UPDATE user SET privacy_consent_version='2025-01' WHERE id=?", user.getId());

        assertThat(privacyService.consentStatus(user.getId()).get("needsReconsent")).isEqualTo(true);
        assertThatThrownBy(() -> consentService.requireActive(user.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("隐私政策已更新");
    }

    @Test
    void accountDeletionCleansPersonalDataAndCancelsPendingOrder() {
        User user = newUser("USER");
        User seller = newUser("USER");
        Book book = newBook(seller.getId(), "待注销书籍");
        OrderBatchRequest orderReq = new OrderBatchRequest();
        orderReq.setBookIds(List.of(book.getId()));
        OrderVO order = orderService.createBatch(user.getId(), orderReq).get(0);
        bookMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Book>()
                .eq(Book::getId, book.getId()).set(Book::getStatus, "sold"));

        AddressRequest address = new AddressRequest();
        address.setReceiver("注销同学");
        address.setPhone("13800002222");
        address.setRegion("北京市 海淀区");
        address.setDetail("某大学 1 号楼");
        addressService.save(user.getId(), address);

        ConsentRequest consent = new ConsentRequest();
        consent.setPolicyType("privacy");
        consent.setAccept(true);
        privacyService.recordConsent(user.getId(), consent, "127.0.0.1", "JUnit");
        jdbc.update("INSERT INTO message(from_id,to_id,content,status,is_read) VALUES(?,?,?,?,0)",
                user.getId(), seller.getId(), "你好", "approved");
        jdbc.update("INSERT INTO favorite(user_id,book_id) VALUES(?,?)", user.getId(), book.getId());
        jdbc.update("INSERT INTO cart(user_id,book_id) VALUES(?,?)", user.getId(), book.getId());
        jdbc.update("INSERT INTO notification(user_id,title,content,type,is_read) VALUES(?,?,?,?,0)",
                user.getId(), "通知", "内容", "system");
        jdbc.update("INSERT INTO review(order_id,from_user_id,to_user_id,rating,content,status) VALUES(?,?,?,?,?,?)",
                order.getId(), user.getId(), seller.getId(), 5, "好评", "approved");
        jdbc.update("INSERT INTO login_log(username,user_id,ip,success,message) VALUES(?,?,?,?,?)",
                user.getUsername(), user.getId(), "127.0.0.1", 1, "登录成功");
        jdbc.update("INSERT INTO real_name_verification(user_id,real_name,id_no_masked,id_no_hmac,status,channel) "
                + "VALUES(?,?,?,?,?,?)", user.getId(), "张三", "110***********1234",
                "hmac-value", "verified", "mock");
        Book ownBook = newBook(user.getId(), "注销卖家在售书");

        DeleteAccountRequest req = new DeleteAccountRequest();
        req.setPassword("Student@123");
        req.setReason("隐私考虑");
        privacyService.deleteAccount(user.getId(), req, "127.0.0.1");

        assertThat(jdbc.queryForObject("SELECT deleted FROM user WHERE id=?", Integer.class, user.getId())).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT username FROM user WHERE id=?", String.class, user.getId()))
                .startsWith("deleted_");
        assertThat(count("address", "user_id", user.getId())).isZero();
        assertThat(count("message", "from_id", user.getId())).isZero();
        assertThat(count("favorite", "user_id", user.getId())).isZero();
        assertThat(count("cart", "user_id", user.getId())).isZero();
        assertThat(count("notification", "user_id", user.getId())).isZero();
        assertThat(count("review", "from_user_id", user.getId())).isZero();
        assertThat(count("user_consent", "user_id", user.getId())).isZero();
        assertThat(count("real_name_verification", "user_id", user.getId())).isZero();
        assertThat(count("login_log", "user_id", user.getId())).isZero();
        assertThat(bookMapper.selectById(ownBook.getId()).getStatus()).isEqualTo("off_shelf");
        assertThat(ordersMapper.selectById(order.getId()).getStatus()).isEqualTo("cancelled");
        assertThat(bookMapper.selectById(book.getId()).getStatus()).isEqualTo("approved");
        assertThat(jdbc.queryForObject("SELECT actor_type FROM audit_log WHERE action='ACCOUNT_DELETE' "
                + "AND target_id=? ORDER BY id DESC LIMIT 1", String.class, user.getId())).isEqualTo("user");
    }

    @Test
    void accountDeletionIsRejectedWhilePaidOrderInProgress() {
        User user = newUser("USER");
        User seller = newUser("USER");
        Book book = newBook(seller.getId(), "进行中订单");
        OrderBatchRequest orderReq = new OrderBatchRequest();
        orderReq.setBookIds(List.of(book.getId()));
        OrderVO order = orderService.createBatch(user.getId(), orderReq).get(0);
        PaymentVO payment = paymentService.create(user.getId(), order.getId(), "mock", "127.0.0.1");
        paymentService.markPaid(payment.getPaymentNo(), payment.getProviderTradeNo(), order.getAmount(), "{}");

        DeleteAccountRequest req = new DeleteAccountRequest();
        req.setPassword("Student@123");
        assertThatThrownBy(() -> privacyService.deleteAccount(user.getId(), req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("进行中订单");
    }

    @Test
    void exportIsRateLimitedAndExpiredDownloadIsRejected() {
        User user = newUser("USER");
        Long firstId = null;
        for (int i = 0; i < 3; i++) {
            Map<String, Object> task = privacyService.createExport(user.getId());
            Long id = ((Number) task.get("id")).longValue();
            if (firstId == null) {
                firstId = id;
            }
            waitCompleted(user.getId(), id);
        }
        assertThatThrownBy(() -> privacyService.createExport(user.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("上限");

        jdbc.update("UPDATE privacy_request SET expires_at = ? WHERE id = ?",
                LocalDateTime.now().minusMinutes(1), firstId);
        Long expiredId = firstId;
        assertThatThrownBy(() -> privacyService.downloadExport(user.getId(), expiredId))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("过期");
    }

    @Test
    void changePhoneSmsSceneIsAccepted() throws Exception {
        mvc.perform(post("/api/verification/sms").contentType(APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("phone", uniquePhone(), "scene", "change_phone"))))
                .andExpect(status().isOk());
    }

    @Test
    void legacyRealNameWithoutHmacRequiresReverification() {
        User user = newUser("USER");
        user.setRealNameStatus("verified");
        userMapper.updateById(user);
        jdbc.update("INSERT INTO real_name_verification(user_id,real_name,id_no_masked,id_no_hash,status,channel) "
                        + "VALUES(?,?,?,?,?,?)",
                user.getId(), "张三", "110***********1234", "legacy-sha256", "verified", "mock");

        Map<String, Object> status = verificationService.status(user.getId());
        assertThat(status.get("status")).isEqualTo("unverified");
        assertThat(status.get("reverifyRequired")).isEqualTo(true);
    }

    @Test
    void sameIdHmacCannotBindTwoUsers() {
        String hmac = "dup-hmac-" + System.nanoTime();
        jdbc.update("INSERT INTO real_name_verification(user_id,real_name,id_no_masked,id_no_hmac,status,channel) "
                        + "VALUES(?,?,?,?,?,?)",
                newUser("USER").getId(), "张三", "110***********1234", hmac, "verified", "mock");
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO real_name_verification(user_id,real_name,id_no_masked,id_no_hmac,status,channel) "
                        + "VALUES(?,?,?,?,?,?)",
                newUser("USER").getId(), "李四", "110***********5678", hmac, "verified", "mock"))
                .isInstanceOf(org.springframework.dao.DuplicateKeyException.class);
    }

    private void waitCompleted(Long userId, Long requestId) {
        for (int i = 0; i < 100; i++) {
            if ("completed".equals(privacyService.exportStatus(userId, requestId).get("status"))) {
                return;
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private int count(String table, String column, Long id) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ?",
                Integer.class, id);
    }

    private String uniquePhone() {
        return "137" + String.format("%08d", Math.abs(System.nanoTime() % 100_000_000L));
    }
}
