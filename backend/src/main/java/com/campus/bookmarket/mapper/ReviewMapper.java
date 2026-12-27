package com.campus.bookmarket.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.bookmarket.entity.Review;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Map;

@Mapper
public interface ReviewMapper extends BaseMapper<Review> {

    @Select("SELECT COUNT(*) AS total, IFNULL(AVG(rating),0) AS avgRating, " +
            "SUM(CASE WHEN rating>=4 THEN 1 ELSE 0 END) AS goodCount, " +
            "SUM(CASE WHEN rating<=2 THEN 1 ELSE 0 END) AS badCount " +
            "FROM review WHERE to_user_id=#{userId} AND status='approved'")
    Map<String, Object> creditStats(@Param("userId") Long userId);
}
