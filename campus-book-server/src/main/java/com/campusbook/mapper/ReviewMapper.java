package com.campusbook.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusbook.entity.Review;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface ReviewMapper extends BaseMapper<Review> {
    @Select("SELECT * FROM review WHERE target_user_id = #{targetUserId}")
    List<Review> findByTargetUserId(Long targetUserId);

    @Select("SELECT * FROM review WHERE order_id = #{orderId} AND reviewer_id = #{reviewerId}")
    Review findByOrderIdAndReviewerId(Long orderId, Long reviewerId);

    @Select("SELECT * FROM review WHERE order_id = #{orderId}")
    Review findByOrderId(Long orderId);
}
