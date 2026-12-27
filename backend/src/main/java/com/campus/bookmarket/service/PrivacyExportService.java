package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.bookmarket.entity.*;
import com.campus.bookmarket.mapper.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 异步生成个人数据导出。负载落 privacy_request.payload，仅本人可在有效期内下载。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PrivacyExportService {

    private final PrivacyRequestMapper privacyRequestMapper;
    private final UserMapper userMapper;
    private final AddressMapper addressMapper;
    private final OrdersMapper ordersMapper;
    private final MessageMapper messageMapper;
    private final ReviewMapper reviewMapper;
    private final BookMapper bookMapper;
    private final FavoriteMapper favoriteMapper;
    private final NotificationMapper notificationMapper;
    private final RefundOrderMapper refundOrderMapper;
    private final PaymentOrderMapper paymentOrderMapper;
    private final ShipmentMapper shipmentMapper;
    private final LoginLogMapper loginLogMapper;
    private final AfterSaleMapper afterSaleMapper;
    private final AfterSaleEventMapper afterSaleEventMapper;
    private final UserConsentMapper consentMapper;
    private final RealNameVerificationMapper realNameMapper;
    private final ContentReportMapper contentReportMapper;
    private final ContentAppealMapper contentAppealMapper;
    private final BookViewLogMapper bookViewLogMapper;
    private final CartMapper cartMapper;
    private final FeedbackMapper feedbackMapper;
    private final BookImageMapper bookImageMapper;
    private final ModerationAssetMapper moderationAssetMapper;
    private final PrivacyRequestMapper userPrivacyRequestMapper;
    private final AuditLogMapper auditLogMapper;
    private final ObjectMapper objectMapper;

    @Value("${app.privacy.policy-version:2026-01}")
    private String policyVersion;

    @Value("${app.privacy.export-retention-days:7}")
    private long retentionDays;

    @Async("privacyExportExecutor")
    public void generate(Long requestId, Long userId) {
        try {
            privacyRequestMapper.update(null, new LambdaUpdateWrapper<PrivacyRequest>()
                    .eq(PrivacyRequest::getId, requestId)
                    .set(PrivacyRequest::getStatus, "processing"));
            User user = userMapper.selectById(userId);
            if (user == null) {
                throw new IllegalStateException("用户不存在");
            }
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("exportedAt", LocalDateTime.now());
            data.put("policyVersion", policyVersion);
            data.put("account", account(user));
            data.put("addresses", addressMapper.selectList(new LambdaQueryWrapper<Address>()
                    .eq(Address::getUserId, userId)));

            List<Orders> orders = ordersMapper.selectList(new LambdaQueryWrapper<Orders>()
                    .and(w -> w.eq(Orders::getBuyerId, userId).or().eq(Orders::getSellerId, userId))
                    .orderByDesc(Orders::getId));
            data.put("orders", orders);
            Set<Long> orderIds = orders.stream().map(Orders::getId).collect(Collectors.toSet());
            if (!orderIds.isEmpty()) {
                data.put("shipments", shipmentMapper.selectList(new LambdaQueryWrapper<Shipment>()
                        .in(Shipment::getOrderId, orderIds)));
            } else {
                data.put("shipments", List.of());
            }
            List<AfterSale> afterSales = afterSaleMapper.selectList(new LambdaQueryWrapper<AfterSale>()
                    .and(w -> w.eq(AfterSale::getBuyerId, userId).or().eq(AfterSale::getSellerId, userId))
                    .orderByDesc(AfterSale::getId));
            data.put("afterSales", afterSales);
            Set<Long> afterSaleIds = afterSales.stream().map(AfterSale::getId).collect(Collectors.toSet());
            data.put("afterSaleEvents", afterSaleIds.isEmpty() ? List.of()
                    : afterSaleEventMapper.selectList(new LambdaQueryWrapper<AfterSaleEvent>()
                    .in(AfterSaleEvent::getAfterSaleId, afterSaleIds)
                    .orderByAsc(AfterSaleEvent::getId)));
            data.put("payments", paymentOrderMapper.selectList(new LambdaQueryWrapper<PaymentOrder>()
                    .eq(PaymentOrder::getBuyerId, userId).orderByDesc(PaymentOrder::getId)));
            data.put("refunds", refundOrderMapper.selectList(new LambdaQueryWrapper<RefundOrder>()
                    .eq(RefundOrder::getBuyerId, userId).orderByDesc(RefundOrder::getId)));
            data.put("messages", messageMapper.selectList(new LambdaQueryWrapper<Message>()
                    .and(w -> w.eq(Message::getFromId, userId).or().eq(Message::getToId, userId))
                    .orderByDesc(Message::getId)));
            data.put("reviews", reviewMapper.selectList(new LambdaQueryWrapper<Review>()
                    .and(w -> w.eq(Review::getFromUserId, userId).or().eq(Review::getToUserId, userId))
                    .orderByDesc(Review::getId)));
            List<Book> books = bookMapper.selectList(new LambdaQueryWrapper<Book>()
                    .eq(Book::getSellerId, userId).orderByDesc(Book::getId));
            data.put("books", books);
            Set<Long> bookIds = books.stream().map(Book::getId).collect(Collectors.toSet());
            data.put("bookImages", bookIds.isEmpty() ? List.of()
                    : bookImageMapper.selectList(new LambdaQueryWrapper<BookImage>()
                    .in(BookImage::getBookId, bookIds).orderByAsc(BookImage::getId)));
            data.put("cart", cartMapper.selectList(new LambdaQueryWrapper<Cart>()
                    .eq(Cart::getUserId, userId).orderByDesc(Cart::getId)));
            data.put("favorites", favoriteMapper.selectList(new LambdaQueryWrapper<Favorite>()
                    .eq(Favorite::getUserId, userId).orderByDesc(Favorite::getId)));
            data.put("notifications", notificationMapper.selectList(new LambdaQueryWrapper<Notification>()
                    .eq(Notification::getUserId, userId).orderByDesc(Notification::getId)));
            data.put("loginLogs", loginLogMapper.selectList(new LambdaQueryWrapper<LoginLog>()
                    .eq(LoginLog::getUserId, userId).orderByDesc(LoginLog::getId)));
            data.put("bookViewLogs", bookViewLogMapper.selectList(new LambdaQueryWrapper<BookViewLog>()
                    .eq(BookViewLog::getUserId, userId).orderByDesc(BookViewLog::getId)));
            data.put("consents", consentMapper.selectList(new LambdaQueryWrapper<UserConsent>()
                    .eq(UserConsent::getUserId, userId).orderByDesc(UserConsent::getId)));
            data.put("reports", contentReportMapper.selectList(new LambdaQueryWrapper<ContentReport>()
                    .eq(ContentReport::getReporterId, userId).orderByDesc(ContentReport::getId))
                    .stream().map(this::maskOwnReport).toList());
            // 被举报记录：别人举报该用户本人、其书籍、其评价或其消息，属于该用户的数据主体权利范围。
            List<Long> reviewIds = reviewMapper.selectList(new LambdaQueryWrapper<Review>()
                            .and(w -> w.eq(Review::getFromUserId, userId).or().eq(Review::getToUserId, userId)))
                    .stream().map(Review::getId).toList();
            List<Long> messageIds = messageMapper.selectList(new LambdaQueryWrapper<Message>()
                            .and(w -> w.eq(Message::getFromId, userId).or().eq(Message::getToId, userId)))
                    .stream().map(Message::getId).toList();
            List<ContentReport> reportsAgainst = new java.util.ArrayList<>(contentReportMapper.selectList(
                    new LambdaQueryWrapper<ContentReport>()
                            .eq(ContentReport::getTargetType, "user").eq(ContentReport::getTargetId, userId)));
            if (!bookIds.isEmpty()) {
                reportsAgainst.addAll(contentReportMapper.selectList(new LambdaQueryWrapper<ContentReport>()
                        .eq(ContentReport::getTargetType, "book")
                        .in(ContentReport::getTargetId, bookIds)));
            }
            if (!reviewIds.isEmpty()) {
                reportsAgainst.addAll(contentReportMapper.selectList(new LambdaQueryWrapper<ContentReport>()
                        .eq(ContentReport::getTargetType, "review")
                        .in(ContentReport::getTargetId, reviewIds)));
            }
            if (!messageIds.isEmpty()) {
                reportsAgainst.addAll(contentReportMapper.selectList(new LambdaQueryWrapper<ContentReport>()
                        .eq(ContentReport::getTargetType, "message")
                        .in(ContentReport::getTargetId, messageIds)));
            }
            reportsAgainst.sort(java.util.Comparator.comparing(ContentReport::getId).reversed());
            data.put("reportsAgainstMe", reportsAgainst.stream().map(this::maskReportAgainstMe).toList());
            data.put("appeals", contentAppealMapper.selectList(new LambdaQueryWrapper<ContentAppeal>()
                    .eq(ContentAppeal::getUserId, userId).orderByDesc(ContentAppeal::getId))
                    .stream().map(this::maskOwnAppeal).toList());
            data.put("feedback", feedbackMapper.selectList(new LambdaQueryWrapper<Feedback>()
                    .eq(Feedback::getUserId, userId).orderByDesc(Feedback::getId)));
            data.put("moderationAssets", moderationAssetMapper.selectList(
                            new LambdaQueryWrapper<ModerationAsset>()
                                    .eq(ModerationAsset::getUserId, userId)
                                    .orderByDesc(ModerationAsset::getId))
                    .stream().map(this::maskAsset).toList());
            data.put("privacyRequests", userPrivacyRequestMapper.selectList(new LambdaQueryWrapper<PrivacyRequest>()
                    .eq(PrivacyRequest::getUserId, userId).orderByDesc(PrivacyRequest::getId)));
            data.put("auditLogs", auditLogMapper.selectList(new LambdaQueryWrapper<AuditLog>()
                    .eq(AuditLog::getActorType, "user")
                    .and(w -> w.eq(AuditLog::getAdminId, userId)
                            .or(o -> o.eq(AuditLog::getAdminId, 0L).eq(AuditLog::getTargetId, userId)))
                    .orderByDesc(AuditLog::getId)));
            data.put("realName", realNameMapper.selectList(new LambdaQueryWrapper<RealNameVerification>()
                    .eq(RealNameVerification::getUserId, userId)
                    .orderByDesc(RealNameVerification::getId))
                    .stream().map(this::maskRealName).toList());

            String payload = objectMapper.writeValueAsString(data);
            privacyRequestMapper.update(null, new LambdaUpdateWrapper<PrivacyRequest>()
                    .eq(PrivacyRequest::getId, requestId)
                    .set(PrivacyRequest::getStatus, "completed")
                    .set(PrivacyRequest::getPayload, payload)
                    .set(PrivacyRequest::getExpiresAt, LocalDateTime.now().plusDays(retentionDays))
                    .set(PrivacyRequest::getProcessedAt, LocalDateTime.now())
                    .set(PrivacyRequest::getErrorMessage, null));
            log.info("privacy_export_completed requestId={} userId={} bytes={}", requestId, userId, payload.length());
        } catch (Exception e) {
            log.error("privacy_export_failed requestId={} userId={}", requestId, userId, e);
            privacyRequestMapper.update(null, new LambdaUpdateWrapper<PrivacyRequest>()
                    .eq(PrivacyRequest::getId, requestId)
                    .set(PrivacyRequest::getStatus, "failed")
                    .set(PrivacyRequest::getErrorMessage, truncate(e.getMessage()))
                    .set(PrivacyRequest::getProcessedAt, LocalDateTime.now()));
        }
    }

    private Map<String, Object> account(User user) {
        Map<String, Object> account = new LinkedHashMap<>();
        account.put("id", user.getId());
        account.put("username", user.getUsername());
        account.put("nickname", user.getNickname());
        account.put("phone", user.getPhone());
        account.put("email", user.getEmail());
        account.put("role", user.getRole());
        account.put("creditScore", user.getCreditScore());
        account.put("realNameStatus", user.getRealNameStatus());
        account.put("createdAt", user.getCreatedAt());
        return account;
    }

    /** 导出时不带哈希/HMAC，只保留脱敏证件号。 */
    private RealNameVerification maskRealName(RealNameVerification record) {
        record.setIdNoHash(null);
        record.setIdNoHmac(null);
        return record;
    }

    /** 导出不暴露对象存储内部 key。 */
    private ModerationAsset maskAsset(ModerationAsset asset) {
        asset.setObjectKey(null);
        return asset;
    }

    /**
     * “别人举报我”的记录脱敏：不暴露举报人身份、凭证内容、处理管理员与处理备注，
     * 仅保留与本人相关的目标、理由、状态与时间线。
     */
    private Map<String, Object> maskReportAgainstMe(ContentReport report) {
        Map<String, Object> masked = new LinkedHashMap<>();
        masked.put("id", report.getId());
        masked.put("targetType", report.getTargetType());
        masked.put("targetId", report.getTargetId());
        masked.put("reasonCode", report.getReasonCode());
        masked.put("description", report.getDescription());
        masked.put("status", report.getStatus());
        masked.put("reporterId", null);
        masked.put("evidenceJson", null);
        masked.put("handlerId", null);
        masked.put("handleNote", null);
        masked.put("handledAt", report.getHandledAt());
        masked.put("createdAt", report.getCreatedAt());
        return masked;
    }

    /**
     * 本人举报/申诉也脱敏处理人与处理备注，避免把管理员内部处理细节导出给普通用户。
     * 本人提交的描述与凭证保留（属于本人数据）。
     */
    private ContentReport maskOwnReport(ContentReport report) {
        report.setHandlerId(null);
        report.setHandleNote(null);
        return report;
    }

    private ContentAppeal maskOwnAppeal(ContentAppeal appeal) {
        appeal.setHandlerId(null);
        appeal.setHandleNote(null);
        return appeal;
    }

    private String truncate(String message) {
        if (message == null) {
            return "导出失败";
        }
        return message.length() > 500 ? message.substring(0, 500) : message;
    }
}
