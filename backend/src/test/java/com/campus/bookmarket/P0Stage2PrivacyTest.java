package com.campus.bookmarket;

import com.campus.bookmarket.dto.DeleteAccountRequest;
import com.campus.bookmarket.dto.FeedbackRequest;
import com.campus.bookmarket.entity.Book;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.service.FeedbackService;
import com.campus.bookmarket.service.PrivacyService;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** 阶段二：注销残留清理与导出内容完整性。 */
class P0Stage2PrivacyTest extends IntegrationTestSupport {

    @Autowired
    private PrivacyService privacyService;
    @Autowired
    private FeedbackService feedbackService;

    @Test
    void accountDeletionClearsResidualPersonalDataAndFiles() throws Exception {
        User user = newUser("USER");
        User seller = newUser("USER");
        Book book = newBook(user.getId(), "注销清理书籍");
        jdbc.update("UPDATE book SET description=?, cover_image=? WHERE id=?",
                "卖家个人描述", "/uploads/book/cover.png", book.getId());

        Path uploadRoot = Path.of(System.getProperty("java.io.tmpdir"), "bookmarket-test-uploads");
        Path bookImage = uploadRoot.resolve("book/20260101/one.png");
        Path evidence = uploadRoot.resolve("evidence/20260101/two.png");
        Files.createDirectories(bookImage.getParent());
        Files.createDirectories(evidence.getParent());
        Files.writeString(bookImage, "book-image", StandardCharsets.UTF_8);
        Files.writeString(evidence, "evidence", StandardCharsets.UTF_8);
        jdbc.update("INSERT INTO book_image(book_id,url,sort) VALUES(?,?,0)",
                book.getId(), "/uploads/book/20260101/one.png");
        jdbc.update("INSERT INTO moderation_asset(user_id,scene,url,object_key,sha256,size,content_type,status) "
                        + "VALUES(?,?,?,?,?,?,?,?)",
                user.getId(), "report", "/uploads/evidence/20260101/two.png",
                "evidence/20260101/two.png", "hash", 8, "image/png", "approved");

        long orderId = insertOrder(user.getId(), seller.getId(), book.getId(), "completed");
        jdbc.update("UPDATE orders SET receiver_name=?, receiver_phone=?, receiver_region=?, receiver_detail=?, "
                        + "address_id=99, remark=? WHERE id=?",
                "注销同学", "13800001234", "北京市海淀区", "某大学1号楼", "放门口", orderId);
        long paymentId = insertPayment(orderId, user.getId());
        jdbc.update("UPDATE payment_order SET client_ip=?, callback_payload=? WHERE id=?",
                "203.0.113.9", "{\"raw\":\"callback\"}", paymentId);
        jdbc.update("INSERT INTO refund_order(refund_no,payment_id,order_id,buyer_id,amount,reason,status) "
                        + "VALUES(?,?,?,?,?,?,?)",
                unique("RF"), paymentId, orderId, user.getId(), 10, "退款原因", "success");
        jdbc.update("INSERT INTO feedback(user_id,type,content,contact,status) VALUES(?,?,?,?,?)",
                user.getId(), "bug", "反馈内容", "13800001234", "pending");
        jdbc.update("INSERT INTO privacy_request(request_no,user_id,type,status,payload) VALUES(?,?,?,?,?)",
                unique("PR"), user.getId(), "export", "completed", "{\"old\":true}");
        jdbc.update("INSERT INTO audit_log(admin_id,actor_type,action,target_type,target_id,detail) "
                + "VALUES(?,'user','ACCOUNT_EXPORT','user',?,?)", user.getId(), user.getId(), "导出");
        // 别人举报该用户本人与其书籍：注销后保留审计行，但描述与凭证必须清除。
        User reporter = newUser("USER");
        jdbc.update("INSERT INTO content_report(reporter_id,target_type,target_id,reason_code,description,"
                        + "evidence_json,status) VALUES(?,?,?,?,?,?,?)",
                reporter.getId(), "user", user.getId(), "abuse", "举报该用户", "[\"/uploads/evidence/a.png\"]", "pending");
        jdbc.update("INSERT INTO content_report(reporter_id,target_type,target_id,reason_code,description,"
                        + "evidence_json,status) VALUES(?,?,?,?,?,?,?)",
                reporter.getId(), "book", book.getId(), "spam", "举报该书籍", "[\"/uploads/evidence/b.png\"]", "pending");
        // 举报本人评价/聊天消息：目标行注销后删除，但举报审计行必须保留并匿名化。
        jdbc.update("INSERT INTO review(order_id,from_user_id,to_user_id,rating,content) "
                + "VALUES(?,?,?,?,?)", 0L, seller.getId(), user.getId(), 5, "评价内容");
        Long reviewId = jdbc.queryForObject("SELECT MAX(id) FROM review", Long.class);
        jdbc.update("INSERT INTO message(from_id,to_id,content) VALUES(?,?,?)",
                user.getId(), seller.getId(), "聊天内容");
        Long messageId = jdbc.queryForObject("SELECT MAX(id) FROM message", Long.class);
        Path reviewEvidence = uploadRoot.resolve("evidence/20260101/review.png");
        Path messageEvidence = uploadRoot.resolve("evidence/20260101/message.png");
        Files.writeString(reviewEvidence, "review-evidence", StandardCharsets.UTF_8);
        Files.writeString(messageEvidence, "message-evidence", StandardCharsets.UTF_8);
        jdbc.update("INSERT INTO content_report(reporter_id,target_type,target_id,reason_code,description,"
                        + "evidence_json,status,handler_id,handle_note) VALUES(?,?,?,?,?,?,?,?,?)",
                reporter.getId(), "review", reviewId, "abuse", "举报该评价",
                "[\"/uploads/evidence/20260101/review.png\"]", "handled", 1L, "处理备注");
        jdbc.update("INSERT INTO content_report(reporter_id,target_type,target_id,reason_code,description,"
                        + "evidence_json,status,handler_id,handle_note) VALUES(?,?,?,?,?,?,?,?,?)",
                reporter.getId(), "message", messageId, "abuse", "举报该消息",
                "[\"/uploads/evidence/20260101/message.png\"]", "handled", 1L, "处理备注");

        DeleteAccountRequest req = new DeleteAccountRequest();
        req.setPassword("Student@123");
        req.setReason("清理测试");
        privacyService.deleteAccount(user.getId(), req, "127.0.0.1");

        Map<String, Object> order = jdbc.queryForMap("SELECT receiver_region, receiver_detail, receiver_phone, "
                + "address_id FROM orders WHERE id=?", orderId);
        assertThat(order.get("receiver_region")).isNull();
        assertThat(order.get("receiver_detail")).isNull();
        assertThat(order.get("receiver_phone")).isNull();
        assertThat(order.get("address_id")).isNull();

        Map<String, Object> payment = jdbc.queryForMap("SELECT client_ip, callback_payload FROM payment_order WHERE id=?",
                paymentId);
        assertThat(payment.get("client_ip")).isNull();
        assertThat(payment.get("callback_payload")).isNull();

        assertThat(count("refund_order", "buyer_id", user.getId())).isZero();
        assertThat(count("feedback", "user_id", user.getId())).isZero();
        assertThat(count("book_image", "book_id", book.getId())).isZero();
        assertThat(count("moderation_asset", "user_id", user.getId())).isZero();
        assertThat(Files.exists(bookImage)).isFalse();
        assertThat(Files.exists(evidence)).isFalse();

        Book cleaned = bookMapper.selectById(book.getId());
        assertThat(cleaned.getDescription()).isNull();
        assertThat(cleaned.getCoverImage()).isNull();

        String payload = jdbc.queryForObject("SELECT payload FROM privacy_request WHERE user_id=? AND type='export' "
                + "AND request_no LIKE 'PR%' ORDER BY id LIMIT 1", String.class, user.getId());
        assertThat(payload).isNull();

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM content_report WHERE reporter_id=?",
                Integer.class, reporter.getId())).isEqualTo(4);
        Map<String, Object> userReport = jdbc.queryForMap("SELECT description, evidence_json FROM content_report "
                + "WHERE target_type='user' AND target_id=?", user.getId());
        assertThat(userReport.get("description")).isEqualTo("举报对象已注销，描述已清除");
        assertThat(userReport.get("evidence_json")).isNull();
        Map<String, Object> bookReport = jdbc.queryForMap("SELECT description, evidence_json FROM content_report "
                + "WHERE target_type='book' AND target_id=?", book.getId());
        assertThat(bookReport.get("description")).isEqualTo("举报对象已注销，描述已清除");
        assertThat(bookReport.get("evidence_json")).isNull();
        // 评价/消息被举报：审计行保留，描述/证据/处理人/处理备注全部清除，证据文件删除。
        Map<String, Object> reviewReport = jdbc.queryForMap("SELECT target_type, description, evidence_json, "
                + "handler_id, handle_note FROM content_report WHERE target_type='review' AND target_id=?", reviewId);
        assertThat(reviewReport.get("description")).isEqualTo("举报对象已注销，描述已清除");
        assertThat(reviewReport.get("evidence_json")).isNull();
        assertThat(reviewReport.get("handler_id")).isNull();
        assertThat(reviewReport.get("handle_note")).isNull();
        Map<String, Object> messageReport = jdbc.queryForMap("SELECT description, evidence_json, handler_id, "
                + "handle_note FROM content_report WHERE target_type='message' AND target_id=?", messageId);
        assertThat(messageReport.get("description")).isEqualTo("举报对象已注销，描述已清除");
        assertThat(messageReport.get("evidence_json")).isNull();
        assertThat(messageReport.get("handler_id")).isNull();
        assertThat(messageReport.get("handle_note")).isNull();
        assertThat(Files.exists(reviewEvidence)).isFalse();
        assertThat(Files.exists(messageEvidence)).isFalse();
        assertThat(count("review", "to_user_id", user.getId())).isZero();
        assertThat(count("message", "from_id", user.getId())).isZero();
    }

    @Test
    void exportContainsAllRequestedSectionsWithoutHardLimit() throws Exception {
        User user = newUser("USER");
        User seller = newUser("USER");
        Book book = newBook(user.getId(), "导出书籍");
        newBook(seller.getId(), "他人书籍");
        jdbc.update("INSERT INTO book_image(book_id,url,sort) VALUES(?,?,0)",
                book.getId(), "/uploads/book/export.png");
        jdbc.update("INSERT INTO cart(user_id,book_id,selected) VALUES(?,?,1)", user.getId(), book.getId());
        jdbc.update("INSERT INTO moderation_asset(user_id,scene,url,object_key,sha256,size,status) "
                        + "VALUES(?,?,?,?,?,?,?)",
                user.getId(), "book", "/uploads/book/export.png", "book/export.png", "hash", 1, "pending");
        jdbc.update("INSERT INTO after_sale(after_sale_no,order_id,buyer_id,seller_id,type,reason_code,"
                        + "description,amount,status) VALUES(?,?,?,?,?,?,?,?,?)",
                unique("AS"), 1L, user.getId(), seller.getId(), "refund_only", "other", "导出售后", 10, "refunded");
        Long afterSaleId = jdbc.queryForObject("SELECT MAX(id) FROM after_sale", Long.class);
        jdbc.update("INSERT INTO after_sale_event(after_sale_id,actor_id,actor_role,action,content) "
                + "VALUES(?,?,?,?,?)", afterSaleId, user.getId(), "buyer", "applied", "发起售后");
        FeedbackRequest feedback = new FeedbackRequest();
        feedback.setType("bug");
        feedback.setContent("导出反馈");
        feedbackService.submit(user.getId(), feedback);
        jdbc.update("INSERT INTO audit_log(admin_id,actor_type,action,target_type,target_id,detail) "
                + "VALUES(?,'user','PRIVACY_EXPORT','user',?,?)", user.getId(), user.getId(), "导出申请");
        // 别人举报该用户：属于数据主体可导出范围。
        jdbc.update("INSERT INTO content_report(reporter_id,target_type,target_id,reason_code,description,status) "
                        + "VALUES(?,?,?,?,?,?)",
                seller.getId(), "user", user.getId(), "abuse", "他人举报我", "pending");
        // 举报本人评价/消息也应导出，并对举报人、证据、处理人、处理备注脱敏。
        jdbc.update("INSERT INTO review(order_id,from_user_id,to_user_id,rating,content) VALUES(?,?,?,?,?)",
                0L, seller.getId(), user.getId(), 4, "导出评价");
        Long exportedReviewId = jdbc.queryForObject("SELECT MAX(id) FROM review", Long.class);
        jdbc.update("INSERT INTO message(from_id,to_id,content) VALUES(?,?,?)",
                seller.getId(), user.getId(), "导出消息");
        Long exportedMessageId = jdbc.queryForObject("SELECT MAX(id) FROM message", Long.class);
        jdbc.update("INSERT INTO content_report(reporter_id,target_type,target_id,reason_code,description,"
                        + "evidence_json,status,handler_id,handle_note) VALUES(?,?,?,?,?,?,?,?,?)",
                seller.getId(), "review", exportedReviewId, "abuse", "举报我的评价",
                "[\"/uploads/evidence/x.png\"]", "handled", 1L, "内部处理备注");
        jdbc.update("INSERT INTO content_report(reporter_id,target_type,target_id,reason_code,description,"
                        + "evidence_json,status,handler_id,handle_note) VALUES(?,?,?,?,?,?,?,?,?)",
                seller.getId(), "message", exportedMessageId, "abuse", "举报我的消息",
                "[\"/uploads/evidence/y.png\"]", "handled", 1L, "内部处理备注");
        // 本人举报/申诉也导出，但管理员处理人与处理备注必须脱敏。
        jdbc.update("INSERT INTO content_report(reporter_id,target_type,target_id,reason_code,description,"
                        + "evidence_json,status,handler_id,handle_note) VALUES(?,?,?,?,?,?,?,?,?)",
                user.getId(), "user", seller.getId(), "abuse", "我举报他人",
                "[\"/uploads/evidence/own.png\"]", "handled", 1L, "管理员内部备注");
        jdbc.update("INSERT INTO content_appeal(user_id,target_type,target_id,reason,status,handler_id,"
                        + "handle_note,handled_at) VALUES(?,?,?,?,?,?,?,NOW())",
                user.getId(), "book", book.getId(), "申诉理由", "rejected", 1L, "申诉处理备注");
        for (int i = 0; i < 520; i++) {
            jdbc.update("INSERT INTO login_log(username,user_id,ip,success,message) VALUES(?,?,?,?,?)",
                    user.getUsername(), user.getId(), "127.0.0.1", 1, "登录成功");
        }

        Map<String, Object> task = privacyService.createExport(user.getId());
        Long requestId = ((Number) task.get("id")).longValue();
        String payload = awaitExport(user.getId(), requestId);
        JsonNode export = json.readTree(payload);

        for (String key : new String[]{"account", "addresses", "orders", "shipments", "afterSales",
                "afterSaleEvents", "payments", "refunds", "messages", "reviews", "books", "bookImages",
                "cart", "favorites", "notifications", "loginLogs", "bookViewLogs", "consents",
                "reports", "reportsAgainstMe", "appeals", "feedback", "moderationAssets", "privacyRequests",
                "auditLogs", "realName"}) {
            assertThat(export.has(key)).as("导出缺少字段 %s", key).isTrue();
        }
        assertThat(export.path("books").size()).isEqualTo(1);
        assertThat(export.path("bookImages").size()).isEqualTo(1);
        assertThat(export.path("cart").size()).isEqualTo(1);
        assertThat(export.path("feedback").size()).isEqualTo(1);
        assertThat(export.path("afterSales").size()).isEqualTo(1);
        assertThat(export.path("afterSaleEvents").size()).isEqualTo(1);
        assertThat(export.path("reportsAgainstMe").size()).isEqualTo(3);
        JsonNode againstUser = null;
        JsonNode againstReview = null;
        for (JsonNode node : export.path("reportsAgainstMe")) {
            if ("user".equals(node.path("targetType").asText())) {
                againstUser = node;
            } else if ("review".equals(node.path("targetType").asText())) {
                againstReview = node;
            }
        }
        assertThat(againstUser).isNotNull();
        assertThat(againstUser.path("description").asText()).isEqualTo("他人举报我");
        assertThat(againstReview).isNotNull();
        assertThat(againstReview.path("description").asText()).isEqualTo("举报我的评价");
        // 脱敏：举报人、证据、处理人与处理备注不落导出。
        for (JsonNode node : export.path("reportsAgainstMe")) {
            assertThat(node.get("reporterId") == null || node.get("reporterId").isNull()).isTrue();
            assertThat(node.get("evidenceJson") == null || node.get("evidenceJson").isNull()).isTrue();
            assertThat(node.get("handlerId") == null || node.get("handlerId").isNull()).isTrue();
            assertThat(node.get("handleNote") == null || node.get("handleNote").isNull()).isTrue();
        }
        assertThat(export.path("reports").size()).isEqualTo(1);
        JsonNode ownReport = export.path("reports").get(0);
        assertThat(ownReport.path("reporterId").asLong()).isEqualTo(user.getId());
        assertThat(ownReport.get("handlerId") == null || ownReport.get("handlerId").isNull()).isTrue();
        assertThat(ownReport.get("handleNote") == null || ownReport.get("handleNote").isNull()).isTrue();
        assertThat(export.path("appeals").size()).isEqualTo(1);
        JsonNode ownAppeal = export.path("appeals").get(0);
        assertThat(ownAppeal.get("handlerId") == null || ownAppeal.get("handlerId").isNull()).isTrue();
        assertThat(ownAppeal.get("handleNote") == null || ownAppeal.get("handleNote").isNull()).isTrue();
        assertThat(export.path("moderationAssets").size()).isEqualTo(1);
        JsonNode objectKey = export.path("moderationAssets").get(0).get("objectKey");
        assertThat(objectKey == null || objectKey.isNull()).isTrue();
        assertThat(export.path("privacyRequests").size()).isGreaterThanOrEqualTo(1);
        assertThat(export.path("auditLogs").size()).isEqualTo(1);
        // 超过旧版 500 条硬上限，验证已取消截断。
        assertThat(export.path("loginLogs").size()).isEqualTo(520);
    }

    private long insertOrder(Long buyerId, Long sellerId, Long bookId, String status) {
        String orderNo = unique("ORD");
        jdbc.update("INSERT INTO orders(order_no,buyer_id,seller_id,book_id,book_title,amount,status,version) "
                        + "VALUES(?,?,?,?,?,?,?,0)",
                orderNo, buyerId, sellerId, bookId, "注销清理书籍", 20, status);
        return jdbc.queryForObject("SELECT id FROM orders WHERE order_no=?", Long.class, orderNo);
    }

    private long insertPayment(long orderId, Long buyerId) {
        String paymentNo = unique("PAY");
        jdbc.update("INSERT INTO payment_order(payment_no,order_id,buyer_id,amount,channel,status,expire_at) "
                        + "VALUES(?,?,?,?,?,?,?)",
                paymentNo, orderId, buyerId, 20, "mock", "success", LocalDateTime.now().plusMinutes(10));
        return jdbc.queryForObject("SELECT id FROM payment_order WHERE payment_no=?", Long.class, paymentNo);
    }

    private String awaitExport(Long userId, Long requestId) {
        for (int i = 0; i < 100; i++) {
            if ("completed".equals(privacyService.exportStatus(userId, requestId).get("status"))) {
                return privacyService.downloadExport(userId, requestId);
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        throw new AssertionError("导出任务未在预期时间内完成");
    }

    private int count(String table, String column, Long id) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ?",
                Integer.class, id);
    }
}
