package com.campus.bookmarket.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.bookmarket.entity.Orders;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface OrdersMapper extends BaseMapper<Orders> {

    @Select("SELECT * FROM orders WHERE id = #{id} FOR UPDATE")
    Orders selectForUpdate(@Param("id") Long id);

    /**
     * 锁定该用户全部非终态订单（买家或卖家），用于注销时关闭“统计→取消”之间的回调竞态。
     * 终态：completed / cancelled。
     */
    @Select("SELECT * FROM orders WHERE (buyer_id = #{userId} OR seller_id = #{userId}) " +
            "AND status IN ('pending','paid','shipped','received') ORDER BY id FOR UPDATE")
    List<Orders> selectUnsettledForUpdate(@Param("userId") Long userId);

    /** 支付：只允许 pending -> paid，记录实际入账支付单并递增 version。 */
    @Update("UPDATE orders SET status='paid', pay_time=#{payTime}, pay_deadline=NULL, " +
            "pay_payment_no=#{paymentNo}, version=version+1, updated_at=NOW() " +
            "WHERE id=#{id} AND status='pending'")
    int markPaidIfPending(@Param("id") Long id, @Param("payTime") LocalDateTime payTime,
                          @Param("paymentNo") String paymentNo);

    /** 历史订单兼容：首次成功回调时绑定入账支付单。 */
    @Update("UPDATE orders SET pay_payment_no=#{paymentNo}, version=version+1, updated_at=NOW() " +
            "WHERE id=#{id} AND pay_payment_no IS NULL")
    int bindPayPaymentIfNull(@Param("id") Long id, @Param("paymentNo") String paymentNo);

    @Update("UPDATE orders SET status='cancelled', cancel_time=#{cancelTime}, cancel_reason=#{reason}, " +
            "close_reason=#{closeReason}, version=version+1, updated_at=NOW() " +
            "WHERE id=#{id} AND status='pending'")
    int cancelIfPending(@Param("id") Long id, @Param("cancelTime") LocalDateTime cancelTime,
                        @Param("reason") String reason, @Param("closeReason") String closeReason);

    @Update("UPDATE orders SET status='shipped', ship_time=#{shipTime}, version=version+1, updated_at=NOW() " +
            "WHERE id=#{id} AND status='paid'")
    int markShippedIfPaid(@Param("id") Long id, @Param("shipTime") LocalDateTime shipTime);

    @Update("UPDATE orders SET status='received', receive_time=#{receiveTime}, version=version+1, updated_at=NOW() " +
            "WHERE id=#{id} AND status='shipped'")
    int markReceivedIfShipped(@Param("id") Long id, @Param("receiveTime") LocalDateTime receiveTime);

    @Update("UPDATE orders SET status='completed', complete_time=#{completeTime}, version=version+1, updated_at=NOW() " +
            "WHERE id=#{id} AND status='received'")
    int markCompletedIfReceived(@Param("id") Long id, @Param("completeTime") LocalDateTime completeTime);

    @Select("SELECT DATE_FORMAT(created_at, '%m-%d') AS day, COUNT(*) AS count " +
            "FROM orders WHERE created_at >= DATE_SUB(CURDATE(), INTERVAL 6 DAY) " +
            "GROUP BY day ORDER BY day")
    List<Map<String, Object>> last7DaysTrend();

    @Select("SELECT IFNULL(SUM(amount), 0) FROM orders WHERE status IN ('paid','shipped','received','completed')")
    java.math.BigDecimal totalTradeAmount();

    @Select("SELECT COUNT(*) FROM orders WHERE DATE(created_at)=CURDATE()")
    long countToday();
}
