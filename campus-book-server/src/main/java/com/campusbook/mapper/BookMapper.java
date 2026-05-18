package com.campusbook.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbook.dto.BookQueryDTO;
import com.campusbook.entity.Book;
import com.campusbook.vo.BookVO;
import org.apache.ibatis.annotations.Param;

public interface BookMapper extends BaseMapper<Book> {
    IPage<BookVO> searchBooks(Page<BookVO> page, @Param("dto") BookQueryDTO dto);
    IPage<BookVO> selectFavoriteBooks(Page<BookVO> page, @Param("userId") Long userId);

    @org.apache.ibatis.annotations.Update("UPDATE book SET view_count = view_count + 1 WHERE id = #{id}")
    void incrementViewCount(Long id);

    @org.apache.ibatis.annotations.Update("UPDATE book SET fav_count = fav_count + 1 WHERE id = #{id}")
    void incrementFavCount(Long id);

    @org.apache.ibatis.annotations.Update("UPDATE book SET fav_count = GREATEST(fav_count - 1, 0) WHERE id = #{id}")
    void decrementFavCount(Long id);
}
