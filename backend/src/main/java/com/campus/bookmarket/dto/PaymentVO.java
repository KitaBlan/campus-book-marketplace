package com.campus.bookmarket.dto;

import com.campus.bookmarket.entity.PaymentOrder;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class PaymentVO {

    private Long id;
    private String paymentNo;
    private Long orderId;
    private String orderNo;
    private BigDecimal amount;
    private String channel;
    private String status;
    private String payUrl;
    private String providerTradeNo;
    private LocalDateTime expireAt;
    private LocalDateTime paidAt;

    public static PaymentVO from(PaymentOrder payment) {
        PaymentVO vo = new PaymentVO();
        BeanUtils.copyProperties(payment, vo);
        return vo;
    }
}
