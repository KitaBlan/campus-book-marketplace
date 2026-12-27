package com.campus.bookmarket.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.bookmarket.entity.Message;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface MessageMapper extends BaseMapper<Message> {

    @Select("SELECT CASE WHEN from_id=#{userId} THEN to_id ELSE from_id END AS peerId, MAX(id) AS maxId " +
            "FROM message WHERE from_id=#{userId} OR to_id=#{userId} GROUP BY peerId ORDER BY maxId DESC")
    List<Map<String, Object>> conversationPeers(@Param("userId") Long userId);

    @Select("SELECT from_id AS peerId, COUNT(*) AS cnt FROM message " +
            "WHERE to_id=#{userId} AND is_read=0 GROUP BY from_id")
    List<Map<String, Object>> unreadByPeer(@Param("userId") Long userId);

    @Select("SELECT COUNT(*) FROM message WHERE to_id=#{userId} AND is_read=0")
    long countUnread(@Param("userId") Long userId);
}
