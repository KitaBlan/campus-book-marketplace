package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.common.PageResult;
import com.campus.bookmarket.dto.AfterSaleHandleRequest;
import com.campus.bookmarket.dto.AfterSaleRequest;
import com.campus.bookmarket.dto.AfterSaleVO;
import com.campus.bookmarket.dto.ArbitrateRequest;
import com.campus.bookmarket.entity.*;
import com.campus.bookmarket.mapper.*;
import com.campus.bookmarket.util.BizNo;
import com.campus.bookmarket.util.SafeText;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AfterSaleService {

    private static final Set<String> TYPES = Set.of("refund_only", "return_refund", "dispute");
    private static final Set<String> REASONS = Set.of("not_received", "damaged", "description_mismatch", "other");
    private static final Set<String> ACTIVE_STATUS = Set.of(
            "applied", "seller_approved", "returning", "returned", "arbitrating");

    private final AfterSaleMapper afterSaleMapper;
    private final AfterSaleEventMapper eventMapper;
    private final OrdersMapper ordersMapper;
    private final PaymentOrderMapper paymentOrderMapper;
    private final UserMapper userMapper;
    private final RefundService refundService;
    private final NotificationService notificationService;
    private final MeterRegistry meterRegistry;
    private final ObjectMapper objectMapper;
    private final ModerationService moderationService;
    private final FileStorageService fileStorageService;

    @Transactional
    public AfterSaleVO apply(Long buyerId, AfterSaleRequest req) {
        if (!TYPES.contains(req.getType())) {
            throw new BusinessException("不支持的售后类型");
        }
        if (!REASONS.contains(req.getReasonCode())) {
            throw new BusinessException("不支持的售后原因");
        }
        Orders order = ordersMapper.selectById(req.getOrderId());
        if (order == null) {
            throw new BusinessException(404, "订单不存在");
        }
        if (!order.getBuyerId().equals(buyerId)) {
            throw new BusinessException(403, "只有买家可以发起售后");
        }
        if (!Set.of("paid", "shipped", "received", "completed").contains(order.getStatus())) {
            throw new BusinessException(409, "当前订单状态不支持售后");
        }
        if (afterSaleMapper.selectCount(new LambdaQueryWrapper<AfterSale>()
                .eq(AfterSale::getOrderId, order.getId())) > 0) {
            throw new BusinessException(409, "该订单已发起过售后，不能重复申请");
        }
        BigDecimal amount = req.getAmount() == null ? order.getAmount() : req.getAmount();
        if (amount.compareTo(order.getAmount()) > 0) {
            throw new BusinessException("申请金额不能超过订单金额");
        }

        AfterSale afterSale = new AfterSale();
        afterSale.setAfterSaleNo(BizNo.next("AS"));
        afterSale.setOrderId(order.getId());
        afterSale.setBuyerId(buyerId);
        afterSale.setSellerId(order.getSellerId());
        afterSale.setType(req.getType());
        afterSale.setReasonCode(req.getReasonCode());
        String description = SafeText.cleanAndTrim(req.getDescription());
        ModerationService.Result moderation = moderationService.checkForReview(description);
        if (moderation.action() == ModerationService.Action.REJECT) {
            throw new BusinessException(400, "售后描述包含违规内容，已被拦截");
        }
        if (req.getImages() != null) {
            req.getImages().stream().filter(StringUtils::hasText)
                    .forEach(url -> fileStorageService.requireApproved(buyerId, url));
        }
        afterSale.setDescription(description);
        afterSale.setModerationLevel(moderation.maxLevel());
        afterSale.setModerationNote(moderation.hits().isEmpty() ? null
                : "命中敏感词 " + moderation.hits().size() + " 个");
        afterSale.setEvidenceJson(toJson(req.getImages()));
        afterSale.setAmount(amount);
        afterSale.setStatus("dispute".equals(req.getType()) ? "arbitrating" : "applied");
        afterSale.setAppliedAt(LocalDateTime.now());
        if ("dispute".equals(req.getType())) {
            afterSale.setEscalatedAt(LocalDateTime.now());
        }
        afterSale.setVersion(0);
        afterSaleMapper.insert(afterSale);
        appendEvent(afterSale.getId(), buyerId, "buyer", "applied", "买家发起售后：" + req.getReasonCode());

        updateOrderAfterSale(order.getId(), afterSale.getStatus());
        notificationService.create(order.getSellerId(), "买家发起售后",
                "订单 " + order.getOrderNo() + " 收到售后申请，请及时处理。", "after_sale", afterSale.getId());
        meterRegistry.counter("bookmarket.after_sale.created", "type", afterSale.getType()).increment();
        log.info("after_sale_applied no={} orderNo={} type={} amount={}",
                afterSale.getAfterSaleNo(), order.getOrderNo(), afterSale.getType(), amount);
        return enrich(List.of(afterSale)).get(0);
    }

    @Transactional
    public AfterSaleVO sellerHandle(Long sellerId, Long id, AfterSaleHandleRequest req) {
        AfterSale afterSale = get(id);
        if (!afterSale.getSellerId().equals(sellerId)) {
            throw new BusinessException(403, "只有卖家可以处理该售后");
        }
        String action = req.getAction();
        if ("approve".equals(action)) {
            requireStatus(afterSale, "applied");
            afterSale.setSellerReply(SafeText.cleanAndTrim(req.getReply()));
            afterSale.setSellerHandledAt(LocalDateTime.now());
            if ("return_refund".equals(afterSale.getType())) {
                afterSale.setStatus("returning");
            } else {
                doRefund(afterSale, "卖家同意售后");
            }
            appendEvent(id, sellerId, "seller", "approved", req.getReply());
            notificationService.create(afterSale.getBuyerId(), "卖家已同意售后",
                    "售后单 " + afterSale.getAfterSaleNo() + " 卖家已同意，请按流程处理。", "after_sale", id);
        } else if ("reject".equals(action)) {
            requireStatus(afterSale, "applied");
            if (!StringUtils.hasText(req.getReply())) {
                throw new BusinessException("拒绝售后时请填写理由");
            }
            afterSale.setSellerReply(SafeText.cleanAndTrim(req.getReply()));
            afterSale.setSellerHandledAt(LocalDateTime.now());
            afterSale.setStatus("seller_rejected");
            appendEvent(id, sellerId, "seller", "rejected", req.getReply());
            notificationService.create(afterSale.getBuyerId(), "卖家拒绝了售后",
                    "售后单 " + afterSale.getAfterSaleNo() + " 被拒绝，如不认可可申请平台介入。", "after_sale", id);
        } else if ("confirm_return".equals(action)) {
            requireStatus(afterSale, "returned");
            doRefund(afterSale, "卖家确认收到退货");
            appendEvent(id, sellerId, "seller", "return_confirmed", req.getReply());
        } else {
            throw new BusinessException("不支持的处理动作");
        }
        persist(afterSale);
        return enrich(List.of(afterSale)).get(0);
    }

    @Transactional
    public AfterSaleVO returnShip(Long buyerId, Long id, String carrierCode, String trackingNo) {
        AfterSale afterSale = get(id);
        if (!afterSale.getBuyerId().equals(buyerId)) {
            throw new BusinessException(403, "只有买家可以填写退货物流");
        }
        requireStatus(afterSale, "returning");
        if (!StringUtils.hasText(trackingNo)) {
            throw new BusinessException("请填写退货运单号");
        }
        afterSale.setReturnCarrier(carrierCode);
        afterSale.setReturnTrackingNo(SafeText.cleanAndTrim(trackingNo));
        afterSale.setStatus("returned");
        persist(afterSale);
        appendEvent(id, buyerId, "buyer", "return_shipped", carrierCode + " " + trackingNo);
        notificationService.create(afterSale.getSellerId(), "买家已寄回商品",
                "售后单 " + afterSale.getAfterSaleNo() + " 买家已寄回，请确认收货后退款。", "after_sale", id);
        return enrich(List.of(afterSale)).get(0);
    }

    /** 买家申请平台介入（卖家拒绝后或纠纷单） */
    @Transactional
    public AfterSaleVO escalate(Long buyerId, Long id) {
        AfterSale afterSale = get(id);
        if (!afterSale.getBuyerId().equals(buyerId)) {
            throw new BusinessException(403, "只有买家可以申请平台介入");
        }
        if (!Set.of("applied", "seller_rejected", "returning", "returned").contains(afterSale.getStatus())) {
            throw new BusinessException(409, "当前状态不能申请平台介入");
        }
        afterSale.setStatus("arbitrating");
        afterSale.setEscalatedAt(LocalDateTime.now());
        persist(afterSale);
        appendEvent(id, buyerId, "buyer", "escalated", "买家申请平台介入");
        meterRegistry.counter("bookmarket.after_sale.escalated").increment();
        return enrich(List.of(afterSale)).get(0);
    }

    /** 平台仲裁：全额退款 / 部分退款 / 驳回 */
    @Transactional
    public AfterSaleVO arbitrate(Long adminId, Long id, ArbitrateRequest req) {
        AfterSale afterSale = get(id);
        if (!Set.of("arbitrating", "applied", "seller_rejected", "returned", "returning").contains(afterSale.getStatus())) {
            throw new BusinessException(409, "当前状态不能仲裁");
        }
        afterSale.setArbitratorId(adminId);
        afterSale.setArbitrateResult(req.getResult());
        afterSale.setArbitrateNote(SafeText.cleanAndTrim(req.getNote()));
        afterSale.setArbitratedAt(LocalDateTime.now());
        if ("reject".equals(req.getResult())) {
            afterSale.setStatus("arbitrated");
            afterSale.setClosedAt(LocalDateTime.now());
        } else {
            if ("partial_refund".equals(req.getResult()) && req.getAmount() == null) {
                throw new BusinessException("部分退款必须填写退款金额");
            }
            BigDecimal amount = req.getAmount() == null ? afterSale.getAmount() : req.getAmount();
            if (amount.compareTo(afterSale.getAmount()) > 0) {
                throw new BusinessException("仲裁退款金额不能超过申请金额");
            }
            doRefund(afterSale, "平台仲裁：" + req.getResult() + "，" + req.getNote(), amount);
        }
        persist(afterSale);
        appendEvent(id, adminId, "admin", "arbitrated", req.getResult() + "：" + req.getNote());
        notificationService.create(afterSale.getBuyerId(), "售后仲裁完成",
                "售后单 " + afterSale.getAfterSaleNo() + " 平台已仲裁：" + req.getResult(), "after_sale", id);
        notificationService.create(afterSale.getSellerId(), "售后仲裁完成",
                "售后单 " + afterSale.getAfterSaleNo() + " 平台已仲裁：" + req.getResult(), "after_sale", id);
        meterRegistry.counter("bookmarket.after_sale.arbitrated", "result", req.getResult()).increment();
        return enrich(List.of(afterSale)).get(0);
    }

    @Transactional
    public AfterSaleVO cancel(Long buyerId, Long id) {
        AfterSale afterSale = get(id);
        if (!afterSale.getBuyerId().equals(buyerId)) {
            throw new BusinessException(403, "只有买家可以撤销售后");
        }
        if (!Set.of("applied", "seller_rejected").contains(afterSale.getStatus())) {
            throw new BusinessException(409, "当前状态不能撤销售后");
        }
        afterSale.setStatus("closed");
        afterSale.setClosedAt(LocalDateTime.now());
        persist(afterSale);
        appendEvent(id, buyerId, "buyer", "cancelled", "买家撤销售后");
        return enrich(List.of(afterSale)).get(0);
    }

    @Transactional
    public void addEvidence(Long userId, Long id, String content) {
        AfterSale afterSale = get(id);
        if (!afterSale.getBuyerId().equals(userId) && !afterSale.getSellerId().equals(userId)) {
            throw new BusinessException(403, "无权补充凭证");
        }
        appendEvent(id, userId, afterSale.getBuyerId().equals(userId) ? "buyer" : "seller",
                "evidence", SafeText.cleanAndTrim(content));
    }

    public PageResult<AfterSaleVO> list(Long userId, String side, String status, int page, int size) {
        LambdaQueryWrapper<AfterSale> qw = new LambdaQueryWrapper<AfterSale>()
                .orderByDesc(AfterSale::getCreatedAt);
        if ("seller".equals(side)) {
            qw.eq(AfterSale::getSellerId, userId);
        } else {
            qw.eq(AfterSale::getBuyerId, userId);
        }
        if (StringUtils.hasText(status) && !"all".equals(status)) {
            qw.eq(AfterSale::getStatus, status);
        }
        Page<AfterSale> p = afterSaleMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.of(enrich(p.getRecords()), p.getTotal(), page, size);
    }

    public PageResult<AfterSaleVO> adminList(String status, String keyword, int page, int size) {
        LambdaQueryWrapper<AfterSale> qw = new LambdaQueryWrapper<AfterSale>()
                .orderByDesc(AfterSale::getCreatedAt);
        if (StringUtils.hasText(status) && !"all".equals(status)) {
            qw.eq(AfterSale::getStatus, status);
        }
        if (StringUtils.hasText(keyword)) {
            qw.like(AfterSale::getAfterSaleNo, keyword);
        }
        Page<AfterSale> p = afterSaleMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.of(enrich(p.getRecords()), p.getTotal(), page, size);
    }

    public AfterSaleVO detail(Long userId, boolean admin, Long id) {
        AfterSale afterSale = get(id);
        if (!admin && !afterSale.getBuyerId().equals(userId) && !afterSale.getSellerId().equals(userId)) {
            throw new BusinessException(403, "无权查看该售后单");
        }
        AfterSaleVO vo = enrich(List.of(afterSale)).get(0);
        vo.setEvents(events(id));
        return vo;
    }

    public List<AfterSaleEvent> events(Long id) {
        return eventMapper.selectList(new LambdaQueryWrapper<AfterSaleEvent>()
                .eq(AfterSaleEvent::getAfterSaleId, id).orderByAsc(AfterSaleEvent::getId));
    }

    private void doRefund(AfterSale afterSale, String reason) {
        doRefund(afterSale, reason, afterSale.getAmount());
    }

    private void doRefund(AfterSale afterSale, String reason, BigDecimal amount) {
        // 统一锁顺序：先锁订单，再锁支付单，避免与支付回调/取消路径反向加锁死锁。
        ordersMapper.selectForUpdate(afterSale.getOrderId());
        PaymentOrder payment = paymentOrderMapper.selectOne(new LambdaQueryWrapper<PaymentOrder>()
                .eq(PaymentOrder::getOrderId, afterSale.getOrderId())
                .in(PaymentOrder::getStatus, "success", "partial_refunded")
                .orderByDesc(PaymentOrder::getId)
                .last("LIMIT 1"));
        if (payment == null || payment.getProviderTradeNo() == null) {
            // 没有线上支付流水时禁止静默标记退款成功，必须转人工线下处理并留痕。
            throw new BusinessException(409, "该订单没有可退款的线上支付记录，请走线下退款并人工登记");
        }
        RefundOrder refund = refundService.refund(payment, afterSale.getId(), amount, reason);
        afterSale.setRefundNo(refund.getRefundNo());
        afterSale.setStatus("success".equals(refund.getStatus()) ? "refunded" : "refund_failed");
        if ("refunded".equals(afterSale.getStatus())) {
            afterSale.setClosedAt(LocalDateTime.now());
        }
    }

    private void persist(AfterSale afterSale) {
        afterSaleMapper.updateById(afterSale);
        updateOrderAfterSale(afterSale.getOrderId(), afterSale.getStatus());
    }

    private void updateOrderAfterSale(Long orderId, String status) {
        ordersMapper.update(null, new LambdaUpdateWrapper<Orders>()
                .eq(Orders::getId, orderId)
                .set(Orders::getAfterSaleStatus, status));
    }

    private void requireStatus(AfterSale afterSale, String expected) {
        if (!expected.equals(afterSale.getStatus())) {
            throw new BusinessException(409, "当前售后状态不允许该操作");
        }
    }

    private AfterSale get(Long id) {
        AfterSale afterSale = afterSaleMapper.selectById(id);
        if (afterSale == null) {
            throw new BusinessException(404, "售后单不存在");
        }
        return afterSale;
    }

    private void appendEvent(Long afterSaleId, Long actorId, String role, String action, String content) {
        AfterSaleEvent event = new AfterSaleEvent();
        event.setAfterSaleId(afterSaleId);
        event.setActorId(actorId);
        event.setActorRole(role);
        event.setAction(action);
        event.setContent(SafeText.cleanAndTrim(content));
        eventMapper.insert(event);
    }

    private String toJson(List<String> images) {
        if (images == null || images.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(images);
        } catch (Exception e) {
            throw new BusinessException(400, "凭证格式不正确");
        }
    }

    private List<AfterSaleVO> enrich(List<AfterSale> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        Set<Long> orderIds = list.stream().map(AfterSale::getOrderId).collect(Collectors.toSet());
        Map<Long, Orders> orders = ordersMapper.selectBatchIds(orderIds).stream()
                .collect(Collectors.toMap(Orders::getId, o -> o));
        Set<Long> userIds = new HashSet<>();
        list.forEach(a -> {
            userIds.add(a.getBuyerId());
            userIds.add(a.getSellerId());
        });
        Map<Long, User> users = userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u));
        List<AfterSaleVO> result = new ArrayList<>();
        for (AfterSale afterSale : list) {
            AfterSaleVO vo = AfterSaleVO.from(afterSale);
            Orders order = orders.get(afterSale.getOrderId());
            if (order != null) {
                vo.setOrderNo(order.getOrderNo());
                vo.setBookTitle(order.getBookTitle());
            }
            User buyer = users.get(afterSale.getBuyerId());
            User seller = users.get(afterSale.getSellerId());
            vo.setBuyerName(buyer == null ? null : buyer.getNickname());
            vo.setSellerName(seller == null ? null : seller.getNickname());
            if (StringUtils.hasText(afterSale.getEvidenceJson())) {
                try {
                    vo.setImages(objectMapper.readValue(afterSale.getEvidenceJson(), new TypeReference<List<String>>() {
                    }));
                } catch (Exception ignored) {
                    vo.setImages(List.of());
                }
            }
            result.add(vo);
        }
        return result;
    }
}
