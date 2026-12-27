package com.campus.bookmarket;

import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.dto.*;
import com.campus.bookmarket.entity.Book;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.service.AfterSaleService;
import com.campus.bookmarket.service.BookService;
import com.campus.bookmarket.service.OrderService;
import com.campus.bookmarket.service.PaymentService;
import com.campus.bookmarket.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** P0-12：书籍/昵称/售后/图片审核与敏感词归一化。 */
class P0ModerationTest extends IntegrationTestSupport {

    @Autowired
    private BookService bookService;
    @Autowired
    private UserService userService;
    @Autowired
    private AfterSaleService afterSaleService;
    @Autowired
    private OrderService orderService;
    @Autowired
    private PaymentService paymentService;

    @Test
    void bookTitleHitsRejectLevelSensitiveWord() {
        User seller = newUser("USER");
        BookRequest req = bookRequest("代考资料出售");
        assertThatThrownBy(() -> bookService.publish(seller.getId(), req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("违规");
    }

    @Test
    void zeroWidthSensitiveWordIsNormalizedAndFlagged() {
        User seller = newUser("USER");
        BookRequest req = bookRequest("加\u200B微信\u200B转账");
        Long bookId = bookService.publish(seller.getId(), req);
        Book book = bookMapper.selectById(bookId);
        assertThat(book.getStatus()).isEqualTo("pending");
        assertThat(book.getModerationLevel()).isEqualTo(2);
        assertThat(book.getModerationNote()).contains("敏感词");
    }

    @Test
    void nicknameAndAfterSaleDescriptionAreModerated() {
        User buyer = newUser("USER");
        User seller = newUser("USER");

        ProfileUpdateRequest profile = new ProfileUpdateRequest();
        profile.setNickname("加微信转账");
        assertThatThrownBy(() -> userService.updateProfile(buyer.getId(), profile, "127.0.0.1"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("昵称");

        Book book = newBook(seller.getId(), "售后审核书");
        OrderBatchRequest orderReq = new OrderBatchRequest();
        orderReq.setBookIds(List.of(book.getId()));
        OrderVO order = orderService.createBatch(buyer.getId(), orderReq).get(0);
        PaymentVO payment = paymentService.create(buyer.getId(), order.getId(), "mock", "127.0.0.1");
        paymentService.markPaid(payment.getPaymentNo(), payment.getProviderTradeNo(), order.getAmount(), "{}");

        AfterSaleRequest afterSale = new AfterSaleRequest();
        afterSale.setOrderId(order.getId());
        afterSale.setType("refund_only");
        afterSale.setReasonCode("other");
        afterSale.setDescription("平台代考，直接退钱");
        afterSale.setAmount(new BigDecimal("10.00"));
        assertThatThrownBy(() -> afterSaleService.apply(buyer.getId(), afterSale))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("售后描述");
    }

    @Test
    void uploadRejectsSensitiveFilenameAndRecordsApprovedAsset() throws Exception {
        User user = newUser("USER");
        byte[] png = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};

        MockMultipartFile bad = new MockMultipartFile("file", "代考凭证.png", "image/png", png);
        mvc.perform(multipart("/api/upload/image").file(bad).param("scene", "after_sale")
                        .header("Authorization", "Bearer " + token(user)))
                .andExpect(status().isBadRequest());

        MockMultipartFile good = new MockMultipartFile("file", "evidence.png", "image/png", png);
        String body = mvc.perform(multipart("/api/upload/image").file(good).param("scene", "after_sale")
                        .header("Authorization", "Bearer " + token(user)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        String url = json.readTree(body).path("data").path("url").asText();
        assertThat(url).startsWith("/uploads/evidence/");
        Integer assets = jdbc.queryForObject("SELECT COUNT(*) FROM moderation_asset WHERE user_id=? AND status='approved'",
                Integer.class, user.getId());
        assertThat(assets).isEqualTo(1);

        // 凭证访问必须登录，且只能上传者本人或管理员读取。
        mvc.perform(get(url)).andExpect(status().isUnauthorized());
        User other = newUser("USER");
        mvc.perform(get(url).header("Authorization", "Bearer " + token(other)))
                .andExpect(status().isForbidden());
        mvc.perform(get(url).header("Authorization", "Bearer " + token(user)))
                .andExpect(status().isOk());
    }

    private BookRequest bookRequest(String title) {
        BookRequest req = new BookRequest();
        req.setTitle(title);
        req.setAuthor("作者");
        req.setIsbn("9787111111111");
        req.setPublisher("出版社");
        req.setMajor("计算机");
        req.setCourse("课程");
        req.setOriginalPrice(new BigDecimal("59.00"));
        req.setPrice(new BigDecimal("20.00"));
        req.setConditionLevel(4);
        req.setCategoryId(seedCategory());
        req.setDescription("九成新，无笔记");
        req.setImages(List.of());
        return req;
    }

    /** 测试库 book_category 可能为空，发布书籍需要二级分类，这里幂等插入一个根+子分类。 */
    private Integer seedCategory() {
        jdbc.update("INSERT IGNORE INTO book_category(id,name,parent_id,sort,status) VALUES(9000,'教材',0,1,1)");
        jdbc.update("INSERT IGNORE INTO book_category(id,name,parent_id,sort,status) VALUES(9001,'计算机',9000,1,1)");
        return 9001;
    }
}
