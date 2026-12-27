package com.campus.bookmarket.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.bookmarket.entity.SmsCode;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface SmsCodeMapper extends BaseMapper<SmsCode> {

    /** 原子消费：并发下同一验证码只允许一次成功。 */
    @Update("UPDATE sms_code SET used=1 WHERE id=#{id} AND used=0")
    int consume(@Param("id") Long id);

    @Update("UPDATE sms_code SET attempts=attempts+1 WHERE id=#{id} AND used=0 AND attempts < #{maxAttempts}")
    int incrementAttempts(@Param("id") Long id, @Param("maxAttempts") int maxAttempts);
}
