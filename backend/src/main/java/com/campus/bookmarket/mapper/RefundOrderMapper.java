package com.campus.bookmarket.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.bookmarket.entity.RefundOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface RefundOrderMapper extends BaseMapper<RefundOrder> {

    @Select("SELECT * FROM refund_order WHERE id = #{id} FOR UPDATE")
    RefundOrder selectForUpdate(@Param("id") Long id);

    @Select("SELECT * FROM refund_order WHERE payment_id = #{paymentId} AND after_sale_id = #{afterSaleId} LIMIT 1")
    RefundOrder selectByPaymentAndAfterSale(@Param("paymentId") Long paymentId,
                                            @Param("afterSaleId") Long afterSaleId);

    /** 已占用/已退金额：成功、处理中（created/processing）、待对账都要计入，避免超退。 */
    @Select("SELECT COALESCE(SUM(amount), 0) FROM refund_order " +
            "WHERE payment_id = #{paymentId} AND status IN ('success','created','processing','needs_reconcile')")
    BigDecimal sumOccupied(@Param("paymentId") Long paymentId);

    /** 重试入账前重新累计额度：排除当前退款单自身，避免把自己算成已占用。 */
    @Select("SELECT COALESCE(SUM(amount), 0) FROM refund_order " +
            "WHERE payment_id = #{paymentId} AND id <> #{excludeId} " +
            "AND status IN ('success','created','processing','needs_reconcile')")
    BigDecimal sumOccupiedExcluding(@Param("paymentId") Long paymentId, @Param("excludeId") Long excludeId);

    /** 待人工对账的退款数量：>0 时冻结该支付单的退款额度。 */
    @Select("SELECT COUNT(*) FROM refund_order WHERE payment_id = #{paymentId} AND status = 'needs_reconcile'")
    int countNeedsReconcile(@Param("paymentId") Long paymentId);

    /**
     * 多实例重试抢占：仅当退款单仍是 failed 时置为 processing。
     * 返回 1 表示本实例拿到渠道调用权，返回 0 表示已被其他实例处理。
     */
    @org.apache.ibatis.annotations.Update("UPDATE refund_order SET status = 'processing', " +
            "fail_reason = NULL, updated_at = NOW() WHERE id = #{id} AND status = 'failed'")
    int markProcessingIfFailed(@Param("id") Long id);

    @Select("SELECT * FROM refund_order WHERE status='failed' AND retry_count < #{maxRetry} " +
            "AND (next_retry_at IS NULL OR next_retry_at <= #{now}) ORDER BY id LIMIT #{limit}")
    List<RefundOrder> selectRetryable(@Param("now") LocalDateTime now,
                                      @Param("maxRetry") int maxRetry,
                                      @Param("limit") int limit);
}
