package com.campus.bookmarket;

import com.campus.bookmarket.dto.AddressRequest;
import com.campus.bookmarket.dto.OrderBatchRequest;
import com.campus.bookmarket.dto.OrderVO;
import com.campus.bookmarket.dto.PaymentVO;
import com.campus.bookmarket.entity.Address;
import com.campus.bookmarket.entity.Book;
import com.campus.bookmarket.entity.Orders;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.mapper.OrdersMapper;
import com.campus.bookmarket.service.AddressService;
import com.campus.bookmarket.service.OrderService;
import com.campus.bookmarket.service.PaymentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthAddressPaymentTest extends IntegrationTestSupport {

    @Autowired
    private AddressService addressService;
    @Autowired
    private OrderService orderService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private OrdersMapper ordersMapper;

    @Test
    void loginErrorIsLocalizedByAcceptLanguage() throws Exception {
        User user = newUser("USER");
        String zh = mvc.perform(post("/api/user/login")
                        .header("Accept-Language", "zh-CN")
                        .contentType(APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("username", user.getUsername(), "password", "bad"))))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        String en = mvc.perform(post("/api/user/login")
                        .header("Accept-Language", "en")
                        .contentType(APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("username", user.getUsername(), "password", "bad"))))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        String ja = mvc.perform(post("/api/user/login")
                        .header("Accept-Language", "ja")
                        .contentType(APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("username", user.getUsername(), "password", "bad"))))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

        assertThat(json.readTree(zh).path("message").asText()).contains("用户名或密码错误");
        String enMessage = json.readTree(en).path("message").asText();
        assertThat(enMessage).doesNotContain("用户名").containsIgnoringCase("password");
        assertThat(json.readTree(ja).path("message").asText()).isNotEqualTo(enMessage);
    }

    @Test
    void everyResponseCarriesTraceIdHeader() throws Exception {
        mvc.perform(get("/api/book/hot").param("limit", "1"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Trace-Id"));
    }

    @Test
    void orderKeepsAddressSnapshotAfterAddressEdited() {
        User buyer = newUser("USER");
        User seller = newUser("USER");
        Book book = newBook(seller.getId(), "数据库系统概念");

        AddressRequest req = new AddressRequest();
        req.setReceiver("张同学");
        req.setPhone("13800001111");
        req.setRegion("上海市 杨浦区");
        req.setDetail("同济大学 1 号楼 101");
        req.setIsDefault(true);
        Address address = addressService.save(buyer.getId(), req);

        OrderBatchRequest orderReq = new OrderBatchRequest();
        orderReq.setBookIds(List.of(book.getId()));
        orderReq.setRemark("当面交易也可");
        List<OrderVO> orders = orderService.createBatch(buyer.getId(), orderReq);

        OrderVO created = orders.get(0);
        assertThat(created.getReceiverName()).isEqualTo("张同学");
        assertThat(created.getReceiverRegion()).isEqualTo("上海市 杨浦区");
        assertThat(created.getPayDeadline()).isNotNull();

        req.setReceiver("李同学");
        req.setDetail("新地址 202");
        addressService.update(buyer.getId(), address.getId(), req);

        Orders reloaded = ordersMapper.selectById(created.getId());
        assertThat(reloaded.getReceiverName()).isEqualTo("张同学");
        assertThat(reloaded.getReceiverDetail()).isEqualTo("同济大学 1 号楼 101");
    }

    @Test
    void mockCashierCompletesPaymentAndReplaysIdempotently() throws Exception {
        User buyer = newUser("USER");
        User seller = newUser("USER");
        Book book = newBook(seller.getId(), "算法导论");
        OrderVO order = orderService.createBatch(buyer.getId(), orderReq(book.getId())).get(0);

        PaymentVO payment = paymentService.create(buyer.getId(), order.getId(), "mock", "127.0.0.1");
        assertThat(payment.getStatus()).isEqualTo("created");
        assertThat(payment.getPayUrl()).contains("cashier");

        String body = json.writeValueAsString(Map.of("paymentNo", payment.getPaymentNo()));
        mvc.perform(post("/api/payments/mock/pay")
                        .header("Authorization", "Bearer " + token(buyer))
                        .contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("success"));
        mvc.perform(post("/api/payments/mock/pay")
                        .header("Authorization", "Bearer " + token(buyer))
                        .contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isOk());

        assertThat(ordersMapper.selectById(order.getId()).getStatus()).isEqualTo("paid");
        assertThat(paymentService.find(payment.getPaymentNo()).getStatus()).isEqualTo("success");
    }

    @Test
    void callbackWithBadSignatureIsRejected() throws Exception {
        String payload = "{\"paymentNo\":\"PAY-NOT-EXIST\",\"amount\":\"20.00\",\"success\":true}";
        mvc.perform(post("/api/payments/callback/mock")
                        .header("X-Channel-Timestamp", String.valueOf(System.currentTimeMillis() / 1000))
                        .header("X-Channel-Signature", "deadbeef")
                        .contentType(APPLICATION_JSON).content(payload))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void timeoutScanClosesOrderRestoresBookAndClosesPayment() {
        User buyer = newUser("USER");
        User seller = newUser("USER");
        Book book = newBook(seller.getId(), "操作系统概念");
        OrderVO order = orderService.createBatch(buyer.getId(), orderReq(book.getId())).get(0);
        PaymentVO payment = paymentService.create(buyer.getId(), order.getId(), "mock", "127.0.0.1");

        jdbc.update("UPDATE orders SET pay_deadline = ? WHERE id = ?",
                LocalDateTime.now().minusMinutes(1), order.getId());
        int cancelled = orderService.timeoutScan();

        assertThat(cancelled).isGreaterThanOrEqualTo(1);
        Orders reloaded = ordersMapper.selectById(order.getId());
        assertThat(reloaded.getStatus()).isEqualTo("cancelled");
        assertThat(reloaded.getCloseReason()).isEqualTo("timeout");
        assertThat(bookMapper.selectById(book.getId()).getStatus()).isEqualTo("approved");
        assertThat(paymentService.find(payment.getPaymentNo()).getStatus()).isEqualTo("closed");
    }

    @Test
    void paymentAfterOrderClosedTriggersAutomaticRefund() {
        User buyer = newUser("USER");
        User seller = newUser("USER");
        Book book = newBook(seller.getId(), "编译原理");
        OrderVO order = orderService.createBatch(buyer.getId(), orderReq(book.getId())).get(0);
        PaymentVO payment = paymentService.create(buyer.getId(), order.getId(), "mock", "127.0.0.1");

        jdbc.update("UPDATE orders SET status='cancelled' WHERE id = ?", order.getId());
        paymentService.markPaid(payment.getPaymentNo(), payment.getProviderTradeNo(), order.getAmount(), "late-callback");

        Integer refunds = jdbc.queryForObject(
                "SELECT COUNT(*) FROM refund_order WHERE order_id = ?", Integer.class, order.getId());
        assertThat(refunds).isEqualTo(1);
        assertThat(ordersMapper.selectById(order.getId()).getStatus()).isEqualTo("cancelled");
    }

    private OrderBatchRequest orderReq(Long bookId) {
        OrderBatchRequest req = new OrderBatchRequest();
        req.setBookIds(List.of(bookId));
        req.setRemark("测试下单 " + new BigDecimal("20.00"));
        return req;
    }
}
