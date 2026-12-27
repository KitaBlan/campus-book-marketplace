package com.campus.bookmarket;

import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.dto.*;
import com.campus.bookmarket.entity.Book;
import com.campus.bookmarket.entity.Message;
import com.campus.bookmarket.entity.Review;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.mapper.ReviewMapper;
import com.campus.bookmarket.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ModerationReportTest extends IntegrationTestSupport {

    @Autowired
    private OrderService orderService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private ReviewService reviewService;
    @Autowired
    private ChatService chatService;
    @Autowired
    private ReportService reportService;
    @Autowired
    private ReviewMapper reviewMapper;

    @Test
    void highRiskReviewIsAutoRejectedAndHidden() {
        User buyer = newUser("USER");
        User seller = newUser("USER");
        Long orderId = receivedOrder(buyer, seller, "高等数学");

        ReviewRequest req = new ReviewRequest();
        req.setOrderId(orderId);
        req.setRating(5);
        req.setContent("这本书可以代写论文，包过");
        reviewService.create(buyer.getId(), req);

        Review review = reviewMapper.selectList(null).get(0);
        assertThat(review.getStatus()).isEqualTo("rejected");
        assertThat(review.getModerationNote()).contains("敏感词");
        assertThat(reviewService.byUser(seller.getId())).isEmpty();
    }

    @Test
    void mediumRiskReviewWaitsForManualApproval() {
        User buyer = newUser("USER");
        User seller = newUser("USER");
        User admin = newUser("ADMIN");
        Long orderId = receivedOrder(buyer, seller, "线性代数");

        ReviewRequest req = new ReviewRequest();
        req.setOrderId(orderId);
        req.setRating(5);
        req.setContent("书不错，可以私下转账便宜点");
        reviewService.create(buyer.getId(), req);

        Review review = reviewMapper.selectList(null).get(0);
        assertThat(review.getStatus()).isEqualTo("pending");
        assertThat(reviewService.byUser(seller.getId())).isEmpty();

        reviewService.moderate(admin.getId(), review.getId(), "approve", "人工复核通过");
        assertThat(reviewService.byUser(seller.getId())).hasSize(1);
    }

    @Test
    void chatMessageWithSensitiveWordIsBlocked() {
        User buyer = newUser("USER");
        User seller = newUser("USER");

        assertThatThrownBy(() -> chatService.save(buyer.getId(), seller.getId(), "有没有赌博网站推荐"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("敏感内容");

        Message message = chatService.save(buyer.getId(), seller.getId(), "同学你好，书还在吗？");
        assertThat(message.getStatus()).isEqualTo("approved");
        assertThat(chatService.history(buyer.getId(), seller.getId())).hasSize(1);
    }

    @Test
    void reportHidesReviewAndAppealRestoresIt() {
        User buyer = newUser("USER");
        User seller = newUser("USER");
        User reporter = newUser("USER");
        User admin = newUser("ADMIN");
        Long orderId = receivedOrder(buyer, seller, "概率论与数理统计");

        ReviewRequest reviewReq = new ReviewRequest();
        reviewReq.setOrderId(orderId);
        reviewReq.setRating(5);
        reviewReq.setContent("书很好，卖家很负责");
        reviewService.create(buyer.getId(), reviewReq);
        Review review = reviewMapper.selectList(null).get(0);
        assertThat(review.getStatus()).isEqualTo("approved");

        ReportRequest reportReq = new ReportRequest();
        reportReq.setTargetType("review");
        reportReq.setTargetId(review.getId());
        reportReq.setReasonCode("abuse");
        reportReq.setDescription("含有不当言论");
        var report = reportService.report(reporter.getId(), reportReq);

        assertThatThrownBy(() -> reportService.report(reporter.getId(), reportReq))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已举报过");

        reportService.handleReport(admin.getId(), report.getId(), "accept", "举报成立");
        assertThat(reviewMapper.selectById(review.getId()).getStatus()).isEqualTo("rejected");
        assertThat(reviewService.byUser(seller.getId())).isEmpty();

        AppealRequest appealReq = new AppealRequest();
        appealReq.setTargetType("review");
        appealReq.setTargetId(review.getId());
        appealReq.setReason("内容为正常交易评价，请求复核");
        var appeal = reportService.appeal(buyer.getId(), appealReq);

        reportService.handleAppeal(admin.getId(), appeal.getId(), "accept", "复核通过，恢复展示");
        assertThat(reviewMapper.selectById(review.getId()).getStatus()).isEqualTo("approved");
        assertThat(reviewService.byUser(seller.getId())).hasSize(1);
    }

    @Test
    void reportOnMissingTargetIsRejected() {
        User reporter = newUser("USER");
        ReportRequest req = new ReportRequest();
        req.setTargetType("book");
        req.setTargetId(999999L);
        req.setReasonCode("spam");
        assertThatThrownBy(() -> reportService.report(reporter.getId(), req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("举报对象不存在");
    }

    private Long receivedOrder(User buyer, User seller, String title) {
        Book book = newBook(seller.getId(), title);
        OrderBatchRequest req = new OrderBatchRequest();
        req.setBookIds(List.of(book.getId()));
        OrderVO order = orderService.createBatch(buyer.getId(), req).get(0);
        PaymentVO payment = paymentService.create(buyer.getId(), order.getId(), "mock", "127.0.0.1");
        paymentService.markPaid(payment.getPaymentNo(), payment.getProviderTradeNo(), order.getAmount(), "test");
        jdbc.update("UPDATE orders SET status='received', receiver_name='张同学' WHERE id = ?", order.getId());
        return order.getId();
    }
}
