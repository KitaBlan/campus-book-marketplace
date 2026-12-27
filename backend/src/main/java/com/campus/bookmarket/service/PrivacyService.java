package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.dto.ConsentRequest;
import com.campus.bookmarket.dto.DeleteAccountRequest;
import com.campus.bookmarket.entity.*;
import com.campus.bookmarket.mapper.*;
import com.campus.bookmarket.security.JwtAuthenticationFilter;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PrivacyService {

    private static final List<String> ACTIVE_ORDER_STATUS = List.of("paid", "shipped", "received");
    private static final List<String> ACTIVE_AFTER_SALE_STATUS = List.of(
            "applied", "seller_approved", "returning", "returned", "arbitrating");

    private final ConsentService consentService;
    private final PrivacyExportService privacyExportService;
    private final PrivacyRequestMapper privacyRequestMapper;
    private final UserMapper userMapper;
    private final AddressMapper addressMapper;
    private final OrdersMapper ordersMapper;
    private final ReviewMapper reviewMapper;
    private final MessageMapper messageMapper;
    private final AfterSaleMapper afterSaleMapper;
    private final AfterSaleEventMapper afterSaleEventMapper;
    private final PaymentOrderMapper paymentOrderMapper;
    private final RefundOrderMapper refundOrderMapper;
    private final ContentReportMapper contentReportMapper;
    private final ContentAppealMapper contentAppealMapper;
    private final UserConsentMapper consentMapper;
    private final RealNameVerificationMapper realNameMapper;
    private final SmsCodeMapper smsCodeMapper;
    private final LoginLogMapper loginLogMapper;
    private final FavoriteMapper favoriteMapper;
    private final CartMapper cartMapper;
    private final NotificationMapper notificationMapper;
    private final BookViewLogMapper bookViewLogMapper;
    private final BookMapper bookMapper;
    private final BookImageMapper bookImageMapper;
    private final FeedbackMapper feedbackMapper;
    private final FileStorageService fileStorageService;
    private final ObjectMapper objectMapper;
    private final PaymentService paymentService;
    private final AuditService auditService;
    private final PasswordEncoder passwordEncoder;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final com.campus.bookmarket.websocket.ChatWebSocketHandler chatWebSocketHandler;

    @Value("${app.privacy.export-retention-days:7}")
    private long retentionDays;

    @Value("${app.privacy.export-daily-limit:3}")
    private long exportDailyLimit;

    public void recordConsent(Long userId, ConsentRequest req, String ip, String userAgent) {
        consentService.record(userId, req, ip, userAgent);
    }

    public List<UserConsent> consents(Long userId) {
        return consentService.list(userId);
    }

    public Map<String, Object> consentStatus(Long userId) {
        return consentService.status(userId);
    }

    /** 创建异步导出任务；同一时间只允许一个进行中任务，并限制每日次数。 */
    public Map<String, Object> createExport(Long userId) {
        long today = privacyRequestMapper.selectCount(new LambdaQueryWrapper<PrivacyRequest>()
                .eq(PrivacyRequest::getUserId, userId).eq(PrivacyRequest::getType, "export")
                .ge(PrivacyRequest::getCreatedAt, LocalDate.now().atStartOfDay()));
        if (today >= exportDailyLimit) {
            throw new BusinessException(429, "今日导出次数已达上限，请明天再试");
        }
        long running = privacyRequestMapper.selectCount(new LambdaQueryWrapper<PrivacyRequest>()
                .eq(PrivacyRequest::getUserId, userId).eq(PrivacyRequest::getType, "export")
                .in(PrivacyRequest::getStatus, List.of("pending", "processing")));
        if (running > 0) {
            throw new BusinessException(409, "已有导出任务正在处理，请稍候");
        }
        PrivacyRequest request = new PrivacyRequest();
        request.setRequestNo("PR" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 4));
        request.setUserId(userId);
        request.setType("export");
        request.setStatus("pending");
        request.setDetail("异步导出个人数据");
        privacyRequestMapper.insert(request);
        privacyExportService.generate(request.getId(), userId);
        log.info("privacy_export_requested requestId={} userId={}", request.getId(), userId);
        return statusMap(request);
    }

    public Map<String, Object> exportStatus(Long userId, Long requestId) {
        PrivacyRequest request = ownedRequest(userId, requestId);
        return statusMap(request);
    }

    public String downloadExport(Long userId, Long requestId) {
        PrivacyRequest request = ownedRequest(userId, requestId);
        if (!"completed".equals(request.getStatus()) || !StringUtils.hasText(request.getPayload())) {
            throw new BusinessException(409, "导出文件尚未生成或已失效");
        }
        if (request.getExpiresAt() != null && request.getExpiresAt().isBefore(LocalDateTime.now())) {
            privacyRequestMapper.update(null, new LambdaUpdateWrapper<PrivacyRequest>()
                    .eq(PrivacyRequest::getId, requestId)
                    .set(PrivacyRequest::getStatus, "expired")
                    .set(PrivacyRequest::getPayload, null));
            throw new BusinessException(410, "导出文件已过期，请重新申请");
        }
        return request.getPayload();
    }

    private PrivacyRequest ownedRequest(Long userId, Long requestId) {
        PrivacyRequest request = privacyRequestMapper.selectById(requestId);
        if (request == null || !request.getUserId().equals(userId)) {
            throw new BusinessException(404, "导出任务不存在");
        }
        return request;
    }

    private Map<String, Object> statusMap(PrivacyRequest request) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", request.getId());
        map.put("requestNo", request.getRequestNo());
        map.put("status", request.getStatus());
        map.put("expiresAt", request.getExpiresAt());
        map.put("errorMessage", request.getErrorMessage());
        map.put("createdAt", request.getCreatedAt());
        return map;
    }

    /**
     * 注销账号：先处理在途订单/售后，再下架在售书籍并清理个人数据，保留必要交易凭证并写审计。
     */
    @Transactional
    public void deleteAccount(Long userId, DeleteAccountRequest req) {
        deleteAccount(userId, req, null);
    }

    @Transactional
    public void deleteAccount(Long userId, DeleteAccountRequest req, String ip) {
        // 先锁 user 行（与下单入口同一把锁），再锁非终态订单，堵住“注销与新建订单并发”的窗口。
        User user = userMapper.selectForUpdate(userId);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        if ("ADMIN".equals(user.getRole())) {
            throw new BusinessException(403, "管理员账号不能自助注销");
        }
        if (!passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            throw new BusinessException("密码不正确");
        }
        // 先锁住该用户全部非终态订单，堵住“统计后支付回调成功”的 TOCTOU 窗口。
        List<Orders> unsettled = ordersMapper.selectUnsettledForUpdate(userId);
        long activeOrders = unsettled.stream()
                .filter(order -> ACTIVE_ORDER_STATUS.contains(order.getStatus()))
                .count();
        if (activeOrders > 0) {
            throw new BusinessException(409, "存在已付款/已发货/已收货的进行中订单，请先完成交易或申请售后");
        }
        long activeAfterSales = afterSaleMapper.selectCount(new LambdaQueryWrapper<AfterSale>()
                .and(w -> w.eq(AfterSale::getBuyerId, userId).or().eq(AfterSale::getSellerId, userId))
                .in(AfterSale::getStatus, ACTIVE_AFTER_SALE_STATUS));
        if (activeAfterSales > 0) {
            throw new BusinessException(409, "存在进行中的售后/纠纷，请先处理完成后再注销");
        }

        cancelPendingOrders(unsettled);
        // 取消后再次加锁复查：若支付回调在锁释放窗口内把订单改为 paid，必须冲突回滚注销。
        boolean paidAfterCancel = ordersMapper.selectUnsettledForUpdate(userId).stream()
                .anyMatch(order -> ACTIVE_ORDER_STATUS.contains(order.getStatus()));
        if (paidAfterCancel) {
            throw new BusinessException(409, "订单状态已变更（支付回调并发），请稍后重试注销");
        }
        offShelfOnSaleBooks(userId);
        cleanPersonalData(userId, user.getPhone(), user.getUsername());

        String anonymous = "deleted_" + userId + "_" + UUID.randomUUID().toString().substring(0, 6);
        LocalDateTime now = LocalDateTime.now();
        String reason = StringUtils.hasText(req.getReason()) ? req.getReason() : "用户主动注销";
        userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getId, userId)
                .set(User::getUsername, anonymous)
                .set(User::getNickname, "已注销用户")
                .set(User::getPhone, null)
                .set(User::getEmail, null)
                .set(User::getAvatar, null)
                .set(User::getAvatarModerationStatus, "approved")
                .set(User::getRealName, null)
                .set(User::getRealNameStatus, "unverified")
                .set(User::getRealNameVerifiedAt, null)
                .set(User::getPrivacyConsentVersion, null)
                .set(User::getTermsConsentVersion, null)
                .set(User::getPassword, passwordEncoder.encode(UUID.randomUUID().toString()))
                .set(User::getStatus, 0)
                .setSql("token_version = token_version + 1")
                .set(User::getDeletedAt, now));
        userMapper.deleteById(userId);
        jwtAuthenticationFilter.evict(userId);
        chatWebSocketHandler.closeUser(userId, "account_deleted");

        PrivacyRequest request = new PrivacyRequest();
        request.setRequestNo("PR" + System.currentTimeMillis());
        request.setUserId(userId);
        request.setType("delete");
        request.setStatus("completed");
        request.setDetail(reason.length() > 500 ? reason.substring(0, 500) : reason);
        request.setProcessedAt(now);
        privacyRequestMapper.insert(request);
        auditService.logUser(userId, "ACCOUNT_DELETE", "user", userId,
                "用户自助注销：" + reason, ip);
        log.info("account_deleted userId={} reason={}", userId, reason);
    }

    /** 取消已加锁的 pending 订单：统一锁顺序为“订单 → 支付单”，与支付回调一致。 */
    private void cancelPendingOrders(List<Orders> unsettled) {
        for (Orders order : unsettled) {
            if (!"pending".equals(order.getStatus())) {
                continue;
            }
            int rows = ordersMapper.cancelIfPending(order.getId(), LocalDateTime.now(),
                    "账号注销自动取消", "account_deleted");
            if (rows > 0) {
                paymentService.closeByOrder(order.getId(), "account_deleted");
                bookMapper.restoreToApproved(order.getBookId());
            }
        }
    }

    private void offShelfOnSaleBooks(Long userId) {
        bookMapper.update(null, new LambdaUpdateWrapper<Book>()
                .eq(Book::getSellerId, userId)
                .in(Book::getStatus, List.of("approved", "pending", "rejected"))
                .set(Book::getStatus, "off_shelf")
                .set(Book::getRejectReason, "卖家注销账号，自动下架")
                .setSql("version = version + 1"));
    }

    private void cleanPersonalData(Long userId, String phone, String username) {
        // 先收集本人相关评价/消息 id：这些对象被举报的记录在注销后仍要保留审计链路并匿名化。
        List<Long> reviewIds = reviewMapper.selectList(new LambdaQueryWrapper<Review>()
                        .and(w -> w.eq(Review::getFromUserId, userId).or().eq(Review::getToUserId, userId)))
                .stream().map(Review::getId).toList();
        List<Long> messageIds = messageMapper.selectList(new LambdaQueryWrapper<Message>()
                        .and(w -> w.eq(Message::getFromId, userId).or().eq(Message::getToId, userId)))
                .stream().map(Message::getId).toList();
        anonymizeReportsAgainstUser(userId, reviewIds, messageIds);
        // 本人发起的举报连同凭证一起删除；被举报记录保留审计行但清空描述/证据/处理意见。
        deleteReportsByReporter(userId);
        messageMapper.delete(new LambdaQueryWrapper<Message>()
                .and(w -> w.eq(Message::getFromId, userId).or().eq(Message::getToId, userId)));
        reviewMapper.delete(new LambdaQueryWrapper<Review>()
                .and(w -> w.eq(Review::getFromUserId, userId).or().eq(Review::getToUserId, userId)));
        addressMapper.delete(new LambdaQueryWrapper<Address>().eq(Address::getUserId, userId));
        favoriteMapper.delete(new LambdaQueryWrapper<Favorite>().eq(Favorite::getUserId, userId));
        cartMapper.delete(new LambdaQueryWrapper<Cart>().eq(Cart::getUserId, userId));
        notificationMapper.delete(new LambdaQueryWrapper<Notification>().eq(Notification::getUserId, userId));
        loginLogMapper.delete(new LambdaQueryWrapper<LoginLog>()
                .and(w -> w.eq(LoginLog::getUserId, userId).or().eq(LoginLog::getUsername, username)));
        bookViewLogMapper.delete(new LambdaQueryWrapper<BookViewLog>().eq(BookViewLog::getUserId, userId));
        consentMapper.delete(new LambdaQueryWrapper<UserConsent>().eq(UserConsent::getUserId, userId));
        realNameMapper.delete(new LambdaQueryWrapper<RealNameVerification>()
                .eq(RealNameVerification::getUserId, userId));
        contentAppealMapper.delete(new LambdaQueryWrapper<ContentAppeal>().eq(ContentAppeal::getUserId, userId));
        // 上传文件按用途清理：审核资产、书籍图片与封面都删除物理文件后清空记录。
        fileStorageService.deleteUserAssets(userId);
        clearBookImages(userId);
        paymentOrderMapper.update(null, new LambdaUpdateWrapper<PaymentOrder>()
                .eq(PaymentOrder::getBuyerId, userId)
                .set(PaymentOrder::getClientIp, null)
                .set(PaymentOrder::getCallbackPayload, null));
        refundOrderMapper.delete(new LambdaQueryWrapper<RefundOrder>()
                .eq(RefundOrder::getBuyerId, userId));
        feedbackMapper.delete(new LambdaQueryWrapper<Feedback>().eq(Feedback::getUserId, userId));
        if (StringUtils.hasText(phone)) {
            smsCodeMapper.delete(new LambdaQueryWrapper<SmsCode>().eq(SmsCode::getPhone, phone));
        }
        List<AfterSale> afterSales = afterSaleMapper.selectList(new LambdaQueryWrapper<AfterSale>()
                .and(w -> w.eq(AfterSale::getBuyerId, userId).or().eq(AfterSale::getSellerId, userId)));
        for (AfterSale afterSale : afterSales) {
            afterSaleEventMapper.delete(new LambdaQueryWrapper<AfterSaleEvent>()
                    .eq(AfterSaleEvent::getAfterSaleId, afterSale.getId()));
            afterSaleMapper.deleteById(afterSale.getId());
        }
        // 已完成/已取消订单保留交易凭证，但清除收货地址快照与备注中的个人信息。
        ordersMapper.update(null, new LambdaUpdateWrapper<Orders>()
                .and(w -> w.eq(Orders::getBuyerId, userId).or().eq(Orders::getSellerId, userId))
                .set(Orders::getAddressId, null)
                .set(Orders::getReceiverName, "已注销用户")
                .set(Orders::getReceiverPhone, null)
                .set(Orders::getReceiverRegion, null)
                .set(Orders::getReceiverDetail, null)
                .set(Orders::getRemark, null));
        privacyRequestMapper.update(null, new LambdaUpdateWrapper<PrivacyRequest>()
                .eq(PrivacyRequest::getUserId, userId)
                .set(PrivacyRequest::getPayload, null));
    }

    /**
     * 匿名化“别人举报该用户/其书籍/其评价/其消息”的记录：保留举报审计行，
     * 清除可能含个人信息的描述、凭证引用、处理人标识与处理备注，并删除凭证文件。
     */
    private void anonymizeReportsAgainstUser(Long userId, List<Long> reviewIds, List<Long> messageIds) {
        List<Long> bookIds = bookMapper.selectList(new LambdaQueryWrapper<Book>()
                        .eq(Book::getSellerId, userId))
                .stream().map(Book::getId).toList();
        LambdaQueryWrapper<ContentReport> qw = new LambdaQueryWrapper<>();
        qw.and(w -> {
            w.eq(ContentReport::getTargetType, "user").eq(ContentReport::getTargetId, userId);
            if (!bookIds.isEmpty()) {
                w.or(x -> x.eq(ContentReport::getTargetType, "book")
                        .in(ContentReport::getTargetId, bookIds));
            }
            if (!reviewIds.isEmpty()) {
                w.or(x -> x.eq(ContentReport::getTargetType, "review")
                        .in(ContentReport::getTargetId, reviewIds));
            }
            if (!messageIds.isEmpty()) {
                w.or(x -> x.eq(ContentReport::getTargetType, "message")
                        .in(ContentReport::getTargetId, messageIds));
            }
        });
        List<ContentReport> reports = contentReportMapper.selectList(qw);
        if (reports.isEmpty()) {
            return;
        }
        for (ContentReport report : reports) {
            deleteReportEvidence(report.getEvidenceJson());
        }
        contentReportMapper.update(null, new LambdaUpdateWrapper<ContentReport>()
                .in(ContentReport::getId, reports.stream().map(ContentReport::getId).toList())
                .set(ContentReport::getDescription, "举报对象已注销，描述已清除")
                .set(ContentReport::getEvidenceJson, null)
                .set(ContentReport::getHandlerId, null)
                .set(ContentReport::getHandleNote, null));
    }

    /** 删除本人发起的举报行及其证据文件。 */
    private void deleteReportsByReporter(Long userId) {
        List<ContentReport> reports = contentReportMapper.selectList(new LambdaQueryWrapper<ContentReport>()
                .eq(ContentReport::getReporterId, userId));
        for (ContentReport report : reports) {
            deleteReportEvidence(report.getEvidenceJson());
        }
        contentReportMapper.delete(new LambdaQueryWrapper<ContentReport>()
                .eq(ContentReport::getReporterId, userId));
    }

    /** 删除举报证据文件；evidence_json 为 URL 数组，解析失败只记录告警不影响注销。 */
    private void deleteReportEvidence(String evidenceJson) {
        if (!StringUtils.hasText(evidenceJson)) {
            return;
        }
        try {
            List<String> urls = objectMapper.readValue(evidenceJson, new TypeReference<List<String>>() {
            });
            urls.forEach(fileStorageService::deleteStoredFileByUrl);
        } catch (Exception e) {
            log.warn("解析举报证据失败，跳过文件删除 evidence={}", evidenceJson, e);
        }
    }

    /** 删除卖家书籍图片与描述（含物理文件），保留订单快照中的书名。 */
    private void clearBookImages(Long userId) {
        List<Book> books = bookMapper.selectList(new LambdaQueryWrapper<Book>()
                .eq(Book::getSellerId, userId));
        List<Long> bookIds = books.stream().map(Book::getId).toList();
        if (!bookIds.isEmpty()) {
            List<BookImage> images = bookImageMapper.selectList(new LambdaQueryWrapper<BookImage>()
                    .in(BookImage::getBookId, bookIds));
            for (BookImage image : images) {
                fileStorageService.deleteStoredFileByUrl(image.getUrl());
            }
            bookImageMapper.delete(new LambdaQueryWrapper<BookImage>().in(BookImage::getBookId, bookIds));
        }
        for (Book book : books) {
            fileStorageService.deleteStoredFileByUrl(book.getCoverImage());
        }
        if (!bookIds.isEmpty()) {
            bookMapper.update(null, new LambdaUpdateWrapper<Book>()
                    .in(Book::getId, bookIds)
                    .set(Book::getDescription, null)
                    .set(Book::getCoverImage, null));
        }
    }

    public List<PrivacyRequest> requests(Long userId) {
        return privacyRequestMapper.selectList(new LambdaQueryWrapper<PrivacyRequest>()
                .eq(PrivacyRequest::getUserId, userId).orderByDesc(PrivacyRequest::getId));
    }

    /** 过期导出清理：保留审计行，清除大字段。 */
    @Scheduled(fixedDelay = 3_600_000, initialDelay = 300_000)
    public void expireOldExports() {
        privacyRequestMapper.update(null, new LambdaUpdateWrapper<PrivacyRequest>()
                .eq(PrivacyRequest::getStatus, "completed")
                .lt(PrivacyRequest::getExpiresAt, LocalDateTime.now())
                .set(PrivacyRequest::getStatus, "expired")
                .set(PrivacyRequest::getPayload, null));
    }
}
