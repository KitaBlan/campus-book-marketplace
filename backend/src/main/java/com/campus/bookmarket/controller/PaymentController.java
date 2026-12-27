package com.campus.bookmarket.controller;

import com.campus.bookmarket.channel.payment.MockPaymentGateway;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.common.Result;
import com.campus.bookmarket.dto.PaymentCreateRequest;
import com.campus.bookmarket.dto.PaymentVO;
import com.campus.bookmarket.entity.PaymentOrder;
import com.campus.bookmarket.service.PaymentService;
import com.campus.bookmarket.util.CurrentUser;
import com.campus.bookmarket.util.IpUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<MockPaymentGateway> mockGateway;
    private final org.springframework.core.env.Environment environment;

    @PostMapping
    public Result<PaymentVO> create(@Valid @RequestBody PaymentCreateRequest req, HttpServletRequest request) {
        return Result.ok(paymentService.create(CurrentUser.id(), req.getOrderId(), req.getChannel(),
                IpUtil.getIp(request)));
    }

    @GetMapping("/order/{orderId}")
    public Result<PaymentVO> detail(@PathVariable Long orderId) {
        return Result.ok(paymentService.detail(CurrentUser.id(), orderId));
    }

    /** 渠道异步回调，验签失败会返回 401；重复回调幂等 */
    @PostMapping("/callback/{channel}")
    public Result<Void> callback(@PathVariable String channel,
                                 @RequestBody String rawBody,
                                 @RequestHeader Map<String, String> headers) {
        paymentService.handleCallback(channel, rawBody, headers);
        return Result.ok();
    }

    /**
     * Mock 收银台确认支付：按真实回调同样的签名链路走一遍，
     * 保证本地演示与生产回调逻辑一致。
     */
    @PostMapping("/mock/pay")
    public Result<PaymentVO> mockPay(@RequestBody Map<String, String> body) {
        if (!environment.getProperty("app.channel.mock.endpoints-enabled", Boolean.class, false)
                || environment.acceptsProfiles(org.springframework.core.env.Profiles.of("prod", "production"))) {
            throw new BusinessException(404, "当前环境未启用 Mock 支付");
        }
        MockPaymentGateway gateway = mockGateway.getIfAvailable();
        if (gateway == null) {
            throw new BusinessException(404, "当前环境未启用 Mock 支付");
        }
        String paymentNo = body.get("paymentNo");
        if (paymentNo == null || paymentNo.isBlank()) {
            throw new BusinessException("缺少支付单号");
        }
        PaymentOrder payment = paymentService.find(paymentNo);
        if (payment == null) {
            throw new BusinessException(404, "支付单不存在");
        }
        if (!payment.getBuyerId().equals(CurrentUser.id())) {
            throw new BusinessException(403, "无权支付该订单");
        }
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("paymentNo", payment.getPaymentNo());
            payload.put("providerTradeNo", payment.getProviderTradeNo());
            payload.put("amount", payment.getAmount().toPlainString());
            payload.put("success", true);
            payload.put("status", "SUCCESS");
            payload.put("message", "mock cashier");
            String rawBody = objectMapper.writeValueAsString(payload);
            String timestamp = String.valueOf(Instant.now().getEpochSecond());
            Map<String, String> headers = Map.of(
                    "X-Channel-Timestamp", timestamp,
                    "X-Channel-Signature", gateway.signForTest(timestamp, rawBody));
            paymentService.handleCallback("mock", rawBody, headers);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(500, "Mock 支付失败");
        }
        return Result.ok(paymentService.detail(CurrentUser.id(), payment.getOrderId()));
    }
}
