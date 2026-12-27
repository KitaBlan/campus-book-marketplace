package com.campus.bookmarket.dto;

import com.campus.bookmarket.entity.Orders;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class OrderVO {

    private Long id;
    private String orderNo;
    private Long buyerId;
    private Long sellerId;
    private Long bookId;
    private String bookTitle;
    private String coverImage;
    private BigDecimal amount;
    private String status;
    private String remark;
    private Long addressId;
    private String receiverName;
    private String receiverPhone;
    private String receiverRegion;
    private String receiverDetail;
    private LocalDateTime payDeadline;
    private String closeReason;
    private String afterSaleStatus;
    private LocalDateTime payTime;
    private LocalDateTime shipTime;
    private LocalDateTime receiveTime;
    private LocalDateTime completeTime;
    private LocalDateTime cancelTime;
    private String cancelReason;
    private LocalDateTime createdAt;

    private String buyerName;
    private String sellerName;
    private String buyerPhoneMasked;
    private String sellerPhoneMasked;
    private Boolean buyerReviewed;
    private Boolean sellerReviewed;

    public static OrderVO from(Orders order) {
        OrderVO vo = new OrderVO();
        BeanUtils.copyProperties(order, vo);
        return vo;
    }
}
