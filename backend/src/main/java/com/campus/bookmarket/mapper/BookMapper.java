package com.campus.bookmarket.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.bookmarket.entity.Book;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

@Mapper
public interface BookMapper extends BaseMapper<Book> {

    /**
     * 原子标记书籍已售，只有 approved 状态才能成功，用于防超卖。
     */
    @Update("UPDATE book SET status='sold', version=version+1, updated_at=NOW() " +
            "WHERE id=#{id} AND status='approved' AND deleted=0")
    int markSold(@Param("id") Long id);

    @Update("UPDATE book SET status='approved', version=version+1, updated_at=NOW() " +
            "WHERE id=#{id} AND status='sold' AND deleted=0")
    int restoreToApproved(@Param("id") Long id);

    @Select("SELECT c.name AS name, COUNT(b.id) AS value FROM book_category c " +
            "LEFT JOIN book b ON b.category_id=c.id AND b.deleted=0 AND b.status='approved' " +
            "WHERE c.parent_id<>0 GROUP BY c.id, c.name ORDER BY value DESC, c.id ASC")
    List<Map<String, Object>> categoryDistribution();

    @Select("SELECT COUNT(*) FROM book WHERE status=#{status} AND deleted=0")
    long countByStatus(@Param("status") String status);
}
