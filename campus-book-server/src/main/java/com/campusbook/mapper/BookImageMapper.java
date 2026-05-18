package com.campusbook.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusbook.entity.BookImage;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface BookImageMapper extends BaseMapper<BookImage> {
    @Select("SELECT * FROM book_image WHERE book_id = #{bookId} ORDER BY sort_order")
    List<BookImage> findByBookId(Long bookId);
}
