package com.campus.bookmarket;

import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.dto.*;
import com.campus.bookmarket.entity.AfterSale;
import com.campus.bookmarket.entity.Book;
import com.campus.bookmarket.entity.Orders;
import com.campus.bookmarket.entity.PaymentOrder;
import com.campus.bookmarket.entity.Shipment;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.mapper.AfterSaleMapper;
import com.campus.bookmarket.mapper.OrdersMapper;
import com.campus.bookmarket.mapper.ShipmentMapper;
import com.campus.bookmarket.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AfterSaleLogisticsTest extends IntegrationTestSupport {

    @Autowired
    private OrderService orderService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private AfterSaleService afterSaleService;
    @Autowired
    private ShipmentService shipmentService;
    @Autowired
    private OrdersMapper ordersMapper;
    @Autowired
    private AfterSaleMapper afterSaleMapper;
    @Autowired
    private ShipmentMapper shipmentMapper;

    @Test
    void returnRefundFlowEndsWithProviderRefund() {
        User buyer = newUser("USER");
        User seller = newUser("USER");
        OrderVO order = paidOrder(buyer, seller, "软件工程导论");

        AfterSaleVO afterSale = apply(buyer, order, "return_refund", "damaged");
        assertThat(afterSale.getStatus()).isEqualTo("applied");

        AfterSaleVO approved = afterSaleService.sellerHandle(seller.getId(), afterSale.getId(), handle("approve", "同意退货"));
        assertThat(approved.getStatus()).isEqualTo("returning");

        AfterSaleVO returned = afterSaleService.returnShip(buyer.getId(), afterSale.getId(), "mock", "RT20260101001");
        assertThat(returned.getStatus()).isEqualTo("returned");

        AfterSaleVO refunded = afterSaleService.sellerHandle(seller.getId(), afterSale.getId(),
                handle("confirm_return", "已收到，退款"));
        assertThat(refunded.getStatus()).isEqualTo("refunded");
        assertThat(refunded.getRefundNo()).startsWith("REF");
        assertThat(jdbc.queryForObject("SELECT status FROM refund_order WHERE after_sale_id = ?",
                String.class, afterSale.getId())).isEqualTo("success");
        assertThat(jdbc.queryForObject("SELECT status FROM payment_order WHERE order_id = ?",
                String.class, order.getId())).isEqualTo("refunded");
        assertThat(afterSaleService.events(afterSale.getId()))
                .extracting(e -> e.getAction())
                .contains("applied", "approved", "return_shipped", "return_confirmed");
    }

    @Test
    void disputeIsArbitratedByAdmin() {
        User buyer = newUser("USER");
        User seller = newUser("USER");
        User admin = newUser("ADMIN");
        OrderVO order = paidOrder(buyer, seller, "通信原理");

        AfterSaleVO dispute = apply(buyer, order, "dispute", "description_mismatch");
        assertThat(dispute.getStatus()).isEqualTo("arbitrating");

        ArbitrateRequest req = new ArbitrateRequest();
        req.setResult("refund");
        req.setNote("商品描述严重不符，支持全额退款");
        AfterSaleVO result = afterSaleService.arbitrate(admin.getId(), dispute.getId(), req);

        assertThat(result.getStatus()).isEqualTo("refunded");
        assertThat(result.getArbitrateResult()).isEqualTo("refund");
        assertThat(result.getArbitratedAt()).isNotNull();
        assertThat(ordersMapper.selectById(order.getId()).getAfterSaleStatus()).isEqualTo("refunded");
    }

    @Test
    void rejectedAfterSaleCanBeEscalatedAndRefusedByAdmin() {
        User buyer = newUser("USER");
        User seller = newUser("USER");
        User admin = newUser("ADMIN");
        OrderVO order = paidOrder(buyer, seller, "Vue.js设计与实现");

        AfterSaleVO applied = apply(buyer, order, "refund_only", "other");
        AfterSaleVO rejected = afterSaleService.sellerHandle(seller.getId(), applied.getId(),
                handle("reject", "书籍已按描述发出"));
        assertThat(rejected.getStatus()).isEqualTo("seller_rejected");

        AfterSaleVO escalated = afterSaleService.escalate(buyer.getId(), applied.getId());
        assertThat(escalated.getStatus()).isEqualTo("arbitrating");

        ArbitrateRequest req = new ArbitrateRequest();
        req.setResult("reject");
        req.setNote("证据不足以证明商品问题");
        AfterSaleVO arbitrated = afterSaleService.arbitrate(admin.getId(), applied.getId(), req);
        assertThat(arbitrated.getStatus()).isEqualTo("arbitrated");
        assertThat(arbitrated.getClosedAt()).isNotNull();
    }

    @Test
    void applyingMoreThanOrderAmountIsRejected() {
        User buyer = newUser("USER");
        User seller = newUser("USER");
        OrderVO order = paidOrder(buyer, seller, "计算机网络");

        AfterSaleRequest req = new AfterSaleRequest();
        req.setOrderId(order.getId());
        req.setType("refund_only");
        req.setReasonCode("other");
        req.setAmount(new BigDecimal("9999.00"));
        assertThatThrownBy(() -> afterSaleService.apply(buyer.getId(), req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("申请金额不能超过订单金额");
    }

    @Test
    void shipmentCreatesTrackingAndOnlyParticipantsCanRead() {
        User buyer = newUser("USER");
        User seller = newUser("USER");
        User stranger = newUser("USER");
        OrderVO order = paidOrder(buyer, seller, "数字电子技术基础");

        ShipOrderRequest shipReq = new ShipOrderRequest();
        shipReq.setCarrierCode("mock");
        shipmentService.ship(seller.getId(), order.getId(), shipReq);

        assertThat(ordersMapper.selectById(order.getId()).getStatus()).isEqualTo("shipped");
        Shipment shipment = shipmentMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Shipment>()
                        .eq(Shipment::getOrderId, order.getId()));
        assertThat(shipment.getTrackingNo()).startsWith("MOCK");

        ShipmentVO tracking = shipmentService.sync(buyer.getId(), false, order.getId());
        assertThat(tracking.getTracks()).isNotEmpty();
        assertThat(tracking.getTracks().get(0).getDescription()).contains("揽收");

        assertThatThrownBy(() -> shipmentService.sync(stranger.getId(), false, order.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("无权查看该订单物流");

        OrderVO received = orderService.receive(buyer.getId(), order.getId());
        assertThat(received.getStatus()).isEqualTo("received");
    }

    private OrderVO paidOrder(User buyer, User seller, String title) {
        Book book = newBook(seller.getId(), title);
        OrderBatchRequest req = new OrderBatchRequest();
        req.setBookIds(List.of(book.getId()));
        OrderVO order = orderService.createBatch(buyer.getId(), req).get(0);
        PaymentVO payment = paymentService.create(buyer.getId(), order.getId(), "mock", "127.0.0.1");
        PaymentOrder paid = paymentService.markPaid(payment.getPaymentNo(), payment.getProviderTradeNo(),
                order.getAmount(), "test");
        assertThat(paid.getStatus()).isEqualTo("success");
        assertThat(ordersMapper.selectById(order.getId()).getStatus()).isEqualTo("paid");
        return order;
    }

    private AfterSaleVO apply(User buyer, OrderVO order, String type, String reasonCode) {
        AfterSaleRequest req = new AfterSaleRequest();
        req.setOrderId(order.getId());
        req.setType(type);
        req.setReasonCode(reasonCode);
        req.setDescription("测试售后描述");
        req.setAmount(order.getAmount());
        return afterSaleService.apply(buyer.getId(), req);
    }

    private AfterSaleHandleRequest handle(String action, String reply) {
        AfterSaleHandleRequest req = new AfterSaleHandleRequest();
        req.setAction(action);
        req.setReply(reply);
        return req;
    }
}
