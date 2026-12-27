package com.campus.bookmarket;

import com.campus.bookmarket.entity.Book;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.mapper.BookMapper;
import com.campus.bookmarket.mapper.UserMapper;
import com.campus.bookmarket.security.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * 集成测试基类：真实 MySQL + Flyway + MockMvc。
 * 每个用例前清空业务表（保留 Flyway 与敏感词基础数据），保证用例互不影响。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTestSupport {

    private static final AtomicInteger SEQ = new AtomicInteger(1);

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected ObjectMapper json;
    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    protected UserMapper userMapper;
    @Autowired
    protected BookMapper bookMapper;
    @Autowired
    protected PasswordEncoder passwordEncoder;
    @Autowired
    protected JwtUtil jwtUtil;

    @BeforeEach
    void cleanDatabase() {
        List.of("moderation_asset", "after_sale_event", "after_sale", "refund_order", "payment_order", "shipment_track",
                "shipment", "content_appeal", "content_report", "privacy_request", "user_consent",
                "real_name_verification", "sms_code", "review", "message", "notification",
                "orders", "cart", "favorite", "book_image", "book", "address",
                "audit_log", "login_log", "book_view_log", "user").forEach(table ->
                jdbc.update("DELETE FROM " + table));
    }

    @AfterEach
    void drainSms() {
        jdbc.update("DELETE FROM sms_code");
    }

    protected String unique(String prefix) {
        return prefix + System.nanoTime() % 1_000_000 + SEQ.getAndIncrement();
    }

    protected User newUser(String role) {
        User user = new User();
        user.setUsername(unique("u"));
        user.setPassword(passwordEncoder.encode("Student@123"));
        user.setNickname("测试用户");
        user.setPhone("138" + String.format("%08d", SEQ.getAndIncrement() % 100_000_000));
        user.setRole(role);
        user.setCreditScore(60);
        user.setStatus(1);
        user.setRealNameStatus("unverified");
        user.setTokenVersion(0);
        user.setDeleted(0);
        userMapper.insert(user);
        return user;
    }

    protected Book newBook(Long sellerId, String title) {
        Book book = new Book();
        book.setTitle(title);
        book.setAuthor("作者");
        book.setIsbn("9787111111111");
        book.setPublisher("出版社");
        book.setMajor("计算机");
        book.setCourse("课程");
        book.setOriginalPrice(new BigDecimal("59.00"));
        book.setPrice(new BigDecimal("20.00"));
        book.setConditionLevel(4);
        book.setCategoryId(10);
        book.setDescription("九成新");
        book.setSellerId(sellerId);
        book.setStatus("approved");
        book.setViewCount(0);
        book.setVersion(0);
        book.setDeleted(0);
        bookMapper.insert(book);
        return book;
    }

    protected String token(User user) {
        return jwtUtil.generateToken(user.getId(), user.getRole(), user.getTokenVersion());
    }

    protected String login(String username, String password) throws Exception {
        String body = mvc.perform(post("/api/user/login")
                        .contentType(APPLICATION_JSON)
                        .content(json.writeValueAsString(java.util.Map.of(
                                "username", username, "password", password))))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).path("data").path("token").asText();
    }
}
