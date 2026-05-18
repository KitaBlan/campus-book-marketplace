package com.campusbook.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusbook.entity.Message;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

public interface MessageMapper extends BaseMapper<Message> {
    List<Map<String, Object>> getConversations(Long userId);

    @Select("SELECT * FROM message WHERE (from_id = #{userId1} AND to_id = #{userId2}) " +
            "OR (from_id = #{userId2} AND to_id = #{userId1}) ORDER BY create_time DESC " +
            "LIMIT #{limit} OFFSET #{offset}")
    List<Message> getMessages(Long userId1, Long userId2, int limit, int offset);
}
