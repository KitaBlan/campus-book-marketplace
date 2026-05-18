package com.campusbook.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campusbook.entity.Order;
import com.campusbook.vo.OrderVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface OrderMapper extends BaseMapper<Order> {
    OrderVO selectOrderVO(Long id);
    List<OrderVO> selectOrderVOByBuyerId(Long buyerId);
    List<OrderVO> selectOrderVOBySellerId(Long sellerId);
    IPage<OrderVO> selectOrderVOPage(IPage<OrderVO> page, @Param("keyword") String keyword, @Param("status") String status);
    IPage<OrderVO> selectOrderVOByUserId(IPage<OrderVO> page, @Param("userId") Long userId, @Param("role") String role, @Param("status") String status);
}
