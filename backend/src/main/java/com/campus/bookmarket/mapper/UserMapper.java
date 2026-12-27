package com.campus.bookmarket.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.bookmarket.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface UserMapper extends BaseMapper<User> {

    /** 锁定用户行：注销与下单共用同一把锁，避免已注销用户并发创建订单。 */
    @Select("SELECT * FROM `user` WHERE id = #{id} FOR UPDATE")
    User selectForUpdate(@Param("id") Long id);
}
