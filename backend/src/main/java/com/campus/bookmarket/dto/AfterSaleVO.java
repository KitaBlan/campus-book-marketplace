package com.campus.bookmarket.dto;

import com.campus.bookmarket.entity.AfterSale;
import com.campus.bookmarket.entity.AfterSaleEvent;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class AfterSaleVO {

    private Long id;
    private String afterSaleNo;
    private Long orderId;
    private String orderNo;
    private String bookTitle;
    private Long buyerId;
    private Long sellerId;
    private String buyerName;
    private String sellerName;
    private String type;
    private String reasonCode;
    private String description;
    private List<String> images = new ArrayList<>();
    private BigDecimal amount;
    private String status;
    private String sellerReply;
    private String returnCarrier;
    private String returnTrackingNo;
    private String refundNo;
    private String arbitrateResult;
    private String arbitrateNote;
    private LocalDateTime appliedAt;
    private LocalDateTime sellerHandledAt;
    private LocalDateTime escalatedAt;
    private LocalDateTime arbitratedAt;
    private LocalDateTime closedAt;

    private List<AfterSaleEvent> events;

    public static AfterSaleVO from(AfterSale afterSale) {
        AfterSaleVO vo = new AfterSaleVO();
        BeanUtils.copyProperties(afterSale, vo);
        return vo;
    }
}
