package com.campus.bookmarket.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.bookmarket.entity.PaymentOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface PaymentOrderMapper extends BaseMapper<PaymentOrder> {

    @Select("SELECT * FROM payment_order WHERE id = #{id} FOR UPDATE")
    PaymentOrder selectForUpdate(@Param("id") Long id);

    @Select("SELECT * FROM payment_order WHERE payment_no = #{paymentNo} FOR UPDATE")
    PaymentOrder selectByPaymentNoForUpdate(@Param("paymentNo") String paymentNo);

    @Select("SELECT * FROM payment_order WHERE payment_no = #{paymentNo}")
    PaymentOrder selectByPaymentNo(@Param("paymentNo") String paymentNo);

    @Select("SELECT * FROM payment_order WHERE provider_trade_no = #{tradeNo} LIMIT 1")
    PaymentOrder selectByProviderTradeNo(@Param("tradeNo") String tradeNo);

    /**
     * 条件入账：只允许未支付/失败/已关闭状态转 success，绝不覆盖 refunded / partial_refunded。
     */
    @Update("UPDATE payment_order SET status='success', provider_trade_no=#{tradeNo}, paid_at=#{paidAt}, " +
            "callback_payload=#{payload}, fail_reason=NULL, version=version+1, updated_at=NOW() " +
            "WHERE id=#{id} AND status IN ('created','paying','failed','closed')")
    int markSuccessIfPayable(@Param("id") Long id, @Param("tradeNo") String tradeNo,
                             @Param("paidAt") LocalDateTime paidAt, @Param("payload") String payload);

    @Update("UPDATE payment_order SET status='failed', fail_reason=#{reason}, callback_payload=#{payload}, " +
            "version=version+1, updated_at=NOW() " +
            "WHERE id=#{id} AND status IN ('created','paying','failed')")
    int markFailedIfUnpaid(@Param("id") Long id, @Param("reason") String reason,
                           @Param("payload") String payload);

    @Update("UPDATE payment_order SET status=#{status}, version=version+1, updated_at=NOW() " +
            "WHERE id=#{id} AND status IN ('success','partial_refunded')")
    int updateRefundStatus(@Param("id") Long id, @Param("status") String status);
}
