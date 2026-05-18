package com.campusbook.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusbook.entity.Favorite;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Select;

public interface FavoriteMapper extends BaseMapper<Favorite> {
    @Select("SELECT * FROM favorite WHERE user_id = #{userId} AND book_id = #{bookId}")
    Favorite findByUserIdAndBookId(Long userId, Long bookId);

    @Delete("DELETE FROM favorite WHERE user_id = #{userId} AND book_id = #{bookId}")
    int deleteByUserIdAndBookId(Long userId, Long bookId);
}
