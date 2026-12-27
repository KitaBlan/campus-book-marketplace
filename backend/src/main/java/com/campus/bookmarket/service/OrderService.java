package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.common.PageResult;
import com.campus.bookmarket.dto.OrderBatchRequest;
import com.campus.bookmarket.dto.OrderVO;
import com.campus.bookmarket.dto.PaymentVO;
import com.campus.bookmarket.dto.ShipOrderRequest;
import com.campus.bookmarket.entity.Address;
import com.campus.bookmarket.entity.Book;
import com.campus.bookmarket.entity.Orders;
import com.campus.bookmarket.entity.Review;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.mapper.BookMapper;
import com.campus.bookmarket.mapper.OrdersMapper;
import com.campus.bookmarket.mapper.ReviewMapper;
import com.campus.bookmarket.mapper.UserMapper;
import com.campus.bookmarket.util.BizNo;
import com.campus.bookmarket.util.MaskUtil;
import com.campus.bookmarket.util.SafeText;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrdersMapper ordersMapper;
    private final BookMapper bookMapper;
    private final UserMapper userMapper;
    private final ReviewMapper reviewMapper;
    private final CartService cartService;
    private final NotificationService notificationService;
    private final AddressService addressService;
    private final PaymentService paymentService;
    private final ShipmentService shipmentService;
    private final MeterRegistry meterRegistry;

    @Value("${app.order.timeout-minutes:30}")
    private long timeoutMinutes;

    @Value("${app.order.auto-complete-days:7}")
    private long autoCompleteDays;

    @Value("${app.order.auto-complete-enabled:true}")
    private boolean autoCompleteEnabled;

    /**
     * 批量下单：逐本原子更新书籍状态（UPDATE ... WHERE status='approved'），
     * 任一失败则整个事务回滚，保证不会超卖、不会出现部分成功。
     * 下单时把收货地址复制为订单快照，后续用户修改地址不影响历史订单。
     */
    @Transactional
    public List<OrderVO> createBatch(Long buyerId, OrderBatchRequest req) {
        List<Long> bookIds = req.getBookIds().stream().filter(Objects::nonNull).distinct().toList();
        if (bookIds.isEmpty()) {
            throw new BusinessException("请选择要购买的书籍");
        }
        if (bookIds.size() > 20) {
            throw new BusinessException("单次最多结算20本书");
        }
        // 先取书籍快照，收集买家与所有卖家；随后按 user id 升序加锁，避免 A 买 B、B 买 A 的锁环。
        List<Book> books = new ArrayList<>();
        for (Long bookId : bookIds) {
            Book book = bookMapper.selectById(bookId);
            if (book == null) {
                throw new BusinessException(404, "书籍不存在或已下架");
            }
            if (book.getSellerId().equals(buyerId)) {
                throw new BusinessException("不能购买自己发布的《{0}》", book.getTitle());
            }
            if (!"approved".equals(book.getStatus())) {
                throw new BusinessException(409, "《{0}》已售出或已下架", book.getTitle());
            }
            books.add(book);
        }
        SortedSet<Long> userIds = new TreeSet<>();
        userIds.add(buyerId);
        books.forEach(book -> userIds.add(book.getSellerId()));
        for (Long userId : userIds) {
            // 与注销共用 user 行锁：注销提交后，等待中的下单必须失败，且不产生订单、不改书籍状态。
            User user = userMapper.selectForUpdate(userId);
            if (user == null || user.getStatus() == null || user.getStatus() != 1) {
                throw new BusinessException(403, "账号已注销或不可用，无法下单");
            }
        }
        Address address = resolveAddress(buyerId, req.getAddressId());
        LocalDateTime payDeadline = LocalDateTime.now().plusMinutes(timeoutMinutes);
        List<OrderVO> created = new ArrayList<>();
        for (Book book : books) {
            Long bookId = book.getId();
            // 原子抢占：只有把 approved 改成 sold 成功的线程才能创建订单
            int rows = bookMapper.markSold(bookId);
            if (rows == 0) {
                throw new BusinessException(409, "《{0}》已被其他同学抢先购买", book.getTitle());
            }
            Orders order = new Orders();
            order.setOrderNo(BizNo.next("BM"));
            order.setBuyerId(buyerId);
            order.setSellerId(book.getSellerId());
            order.setBookId(bookId);
            order.setBookTitle(book.getTitle());
            order.setCoverImage(book.getCoverImage());
            order.setAmount(book.getPrice());
            order.setStatus("pending");
            order.setRemark(SafeText.cleanAndTrim(req.getRemark()));
            order.setPayDeadline(payDeadline);
            order.setVersion(0);
            if (address != null) {
                order.setAddressId(address.getId());
                order.setReceiverName(address.getReceiver());
                order.setReceiverPhone(address.getPhone());
                order.setReceiverRegion(address.getRegion());
                order.setReceiverDetail(address.getDetail());
            }
            ordersMapper.insert(order);
            created.add(toVO(order));
            notificationService.create(book.getSellerId(), "你有新的订单",
                    "《" + book.getTitle() + "》已被人下单，请在买家付款后及时发货。", "order", order.getId());
        }
        cartService.clear(buyerId, bookIds);
        meterRegistry.counter("bookmarket.order.created").increment(created.size());
        return created;
    }

    private Address resolveAddress(Long buyerId, Long addressId) {
        if (addressId != null) {
            return addressService.owned(buyerId, addressId);
        }
        return addressService.defaultOf(buyerId);
    }

    private Orders get(Long orderId) {
        Orders order = ordersMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(404, "订单不存在");
        }
        return order;
    }

    /**
     * 兼容旧前端的快捷支付：创建支付单后在 Mock 渠道直接完成支付。
     * 真实渠道请调用 /api/payments 获取收银台地址并等待回调。
     */
    @Transactional
    public OrderVO pay(Long buyerId, Long orderId) {
        Orders order = get(orderId);
        checkBuyer(buyerId, order);
        if (!"pending".equals(order.getStatus())) {
            throw new BusinessException(409, "仅待付款订单可以付款，当前状态：{0}", statusText(order.getStatus()));
        }
        PaymentVO payment = paymentService.create(buyerId, orderId, null, null);
        if ("mock".equals(payment.getChannel())) {
            paymentService.markPaid(payment.getPaymentNo(), payment.getProviderTradeNo(), order.getAmount(), "quick-pay");
        }
        return detail(buyerId, false, orderId);
    }

    @Transactional
    public OrderVO ship(Long sellerId, Long orderId, ShipOrderRequest req) {
        shipmentService.ship(sellerId, orderId, req);
        return detail(sellerId, false, orderId);
    }

    @Transactional
    public OrderVO receive(Long buyerId, Long orderId) {
        Orders order = get(orderId);
        checkBuyer(buyerId, order);
        if (!"shipped".equals(order.getStatus())) {
            throw new BusinessException(409, "仅已发货订单可以确认收货，当前状态：{0}", statusText(order.getStatus()));
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = ordersMapper.markReceivedIfShipped(orderId, now);
        if (rows == 0) {
            throw new BusinessException(409, "订单状态已被其他操作修改，请刷新后重试");
        }
        notificationService.create(order.getSellerId(), "买家已确认收货",
                "订单 " + order.getOrderNo() + " 已完成收货，快去评价买家吧。", "order", orderId);
        return toVO(ordersMapper.selectById(orderId));
    }

    @Transactional
    public OrderVO complete(Long buyerId, Long orderId) {
        Orders order = get(orderId);
        checkBuyer(buyerId, order);
        if (!"received".equals(order.getStatus())) {
            throw new BusinessException(409, "仅已收货订单可以完成交易");
        }
        int rows = ordersMapper.markCompletedIfReceived(orderId, LocalDateTime.now());
        if (rows == 0) {
            throw new BusinessException(409, "订单状态已被其他操作修改，请刷新后重试");
        }
        return toVO(ordersMapper.selectById(orderId));
    }

    @Transactional
    public OrderVO cancel(Long buyerId, Long orderId, String reason) {
        // 统一锁顺序：先锁订单，再关闭支付单，与支付回调/超时/注销保持一致，避免反向加锁死锁。
        Orders order = ordersMapper.selectForUpdate(orderId);
        if (order == null) {
            throw new BusinessException(404, "订单不存在");
        }
        checkBuyer(buyerId, order);
        if (!"pending".equals(order.getStatus())) {
            throw new BusinessException(409, "仅待付款订单可以取消，当前状态：{0}", statusText(order.getStatus()));
        }
        String cancelReason = SafeText.cleanAndTrim(reason == null ? "买家主动取消" : reason);
        paymentService.closeByOrder(orderId, "order_cancelled");
        int rows = ordersMapper.cancelIfPending(orderId, LocalDateTime.now(), cancelReason, "user");
        if (rows == 0) {
            throw new BusinessException(409, "订单状态已被其他操作修改，请刷新后重试");
        }
        // 只有取消条件更新成功，才恢复书籍，避免误恢复已支付订单的库存。
        bookMapper.restoreToApproved(order.getBookId());
        notificationService.create(order.getSellerId(), "订单已取消",
                "订单 " + order.getOrderNo() + " 已被买家取消，书籍已重新上架。", "order", orderId);
        return toVO(ordersMapper.selectById(orderId));
    }

    private void updateWithLock(Orders order) {
        int rows = ordersMapper.updateById(order);
        if (rows == 0) {
            throw new BusinessException(409, "订单状态已被其他操作修改，请刷新后重试");
        }
    }

    private void checkBuyer(Long buyerId, Orders order) {
        if (!order.getBuyerId().equals(buyerId)) {
            throw new BusinessException(403, "无权操作该订单");
        }
    }

    public PageResult<OrderVO> list(Long userId, String view, String status, int page, int size) {
        LambdaQueryWrapper<Orders> qw = new LambdaQueryWrapper<Orders>().orderByDesc(Orders::getCreatedAt);
        if ("seller".equals(view)) {
            qw.eq(Orders::getSellerId, userId);
        } else {
            qw.eq(Orders::getBuyerId, userId);
        }
        if (status != null && !status.isBlank() && !"all".equals(status)) {
            qw.eq(Orders::getStatus, status);
        }
        Page<Orders> p = ordersMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.of(enrich(p.getRecords()), p.getTotal(), page, size);
    }

    public PageResult<OrderVO> adminList(String status, String keyword, int page, int size) {
        LambdaQueryWrapper<Orders> qw = new LambdaQueryWrapper<Orders>().orderByDesc(Orders::getCreatedAt);
        if (status != null && !status.isBlank() && !"all".equals(status)) {
            qw.eq(Orders::getStatus, status);
        }
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like(Orders::getOrderNo, keyword).or().like(Orders::getBookTitle, keyword));
        }
        Page<Orders> p = ordersMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.of(enrich(p.getRecords()), p.getTotal(), page, size);
    }

    public OrderVO detail(Long userId, boolean admin, Long orderId) {
        Orders order = get(orderId);
        if (!admin && !order.getBuyerId().equals(userId) && !order.getSellerId().equals(userId)) {
            throw new BusinessException(403, "无权查看该订单");
        }
        return enrich(List.of(order)).get(0);
    }

    private List<OrderVO> enrich(List<Orders> orders) {
        if (orders.isEmpty()) {
            return List.of();
        }
        Set<Long> userIds = new HashSet<>();
        orders.forEach(o -> {
            userIds.add(o.getBuyerId());
            userIds.add(o.getSellerId());
        });
        Map<Long, User> users = userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        Map<Long, Set<Long>> reviewedByOrder = new HashMap<>();
        reviewMapper.selectList(new LambdaQueryWrapper<Review>()
                        .in(Review::getOrderId, orders.stream().map(Orders::getId).toList()))
                .forEach(r -> reviewedByOrder.computeIfAbsent(r.getOrderId(), k -> new HashSet<>()).add(r.getFromUserId()));
        List<OrderVO> result = new ArrayList<>();
        for (Orders order : orders) {
            OrderVO vo = toVO(order);
            User buyer = users.get(order.getBuyerId());
            User seller = users.get(order.getSellerId());
            vo.setBuyerName(buyer == null ? "已注销用户" : displayName(buyer));
            vo.setSellerName(seller == null ? "已注销用户" : displayName(seller));
            if (buyer != null) {
                vo.setBuyerPhoneMasked(MaskUtil.phone(buyer.getPhone()));
            }
            if (seller != null) {
                vo.setSellerPhoneMasked(MaskUtil.phone(seller.getPhone()));
            }
            Set<Long> reviewed = reviewedByOrder.getOrDefault(order.getId(), Set.of());
            vo.setBuyerReviewed(reviewed.contains(order.getBuyerId()));
            vo.setSellerReviewed(reviewed.contains(order.getSellerId()));
            result.add(vo);
        }
        return result;
    }

    private String displayName(User user) {
        return user.getNickname() == null ? user.getUsername() : user.getNickname();
    }

    private OrderVO toVO(Orders order) {
        OrderVO vo = OrderVO.from(order);
        vo.setBuyerReviewed(false);
        vo.setSellerReviewed(false);
        return vo;
    }

    public static String statusText(String status) {
        return switch (status) {
            case "pending" -> "待付款";
            case "paid" -> "已付款";
            case "shipped" -> "已发货";
            case "received" -> "已收货";
            case "completed" -> "已完成";
            case "cancelled" -> "已取消";
            default -> status;
        };
    }

    /** 每 5 分钟扫描一次超时未付款订单，到期自动取消并恢复书籍上架 */
    @Scheduled(fixedDelay = 300_000, initialDelay = 60_000)
    public void scheduledTimeoutScan() {
        try {
            int count = timeoutScan();
            if (count > 0) {
                log.info("超时订单自动取消完成，共 {} 笔", count);
            }
        } catch (Exception e) {
            log.error("超时订单扫描失败", e);
        }
    }

    @Transactional
    public int timeoutScan() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime legacyDeadline = now.minusMinutes(timeoutMinutes);
        List<Orders> expired = ordersMapper.selectList(new LambdaQueryWrapper<Orders>()
                .eq(Orders::getStatus, "pending")
                .and(w -> w.lt(Orders::getPayDeadline, now)
                        .or(x -> x.isNull(Orders::getPayDeadline).lt(Orders::getCreatedAt, legacyDeadline)))
                .last("LIMIT 200"));
        int count = 0;
        for (Orders order : expired) {
            // 与支付回调统一锁顺序：先锁订单，再关闭支付单；拿锁后以最新状态为准。
            Orders locked = ordersMapper.selectForUpdate(order.getId());
            if (locked == null || !"pending".equals(locked.getStatus())) {
                continue;
            }
            paymentService.closeByOrder(locked.getId(), "order_timeout");
            int rows = ordersMapper.cancelIfPending(locked.getId(), now,
                    "超时未付款，系统自动取消", "timeout");
            if (rows > 0) {
                bookMapper.restoreToApproved(locked.getBookId());
                notificationService.create(locked.getBuyerId(), "订单已自动取消",
                        "订单 " + locked.getOrderNo() + " 超过 " + timeoutMinutes + " 分钟未付款，已自动取消。",
                        "order", locked.getId());
                meterRegistry.counter("bookmarket.order.timeout_cancelled").increment();
                count++;
            }
        }
        return count;
    }

    /** 已收货超过 N 天自动完成，避免交易长期悬置 */
    @Scheduled(fixedDelay = 3_600_000, initialDelay = 120_000)
    public void scheduledAutoComplete() {
        if (!autoCompleteEnabled) {
            return;
        }
        try {
            int count = autoComplete();
            if (count > 0) {
                log.info("超时自动完成订单 {} 笔", count);
            }
        } catch (Exception e) {
            log.error("自动完成订单失败", e);
        }
    }

    @Transactional
    public int autoComplete() {
        LocalDateTime deadline = LocalDateTime.now().minusDays(autoCompleteDays);
        List<Orders> list = ordersMapper.selectList(new LambdaQueryWrapper<Orders>()
                .eq(Orders::getStatus, "received")
                .lt(Orders::getReceiveTime, deadline)
                .last("LIMIT 200"));
        int count = 0;
        for (Orders order : list) {
            if (ordersMapper.markCompletedIfReceived(order.getId(), LocalDateTime.now()) > 0) {
                count++;
            }
        }
        return count;
    }
}
