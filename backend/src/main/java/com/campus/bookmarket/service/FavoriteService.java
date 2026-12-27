package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.dto.BookVO;
import com.campus.bookmarket.entity.Book;
import com.campus.bookmarket.entity.Favorite;
import com.campus.bookmarket.mapper.BookMapper;
import com.campus.bookmarket.mapper.FavoriteMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class FavoriteService {

    private final FavoriteMapper favoriteMapper;
    private final BookMapper bookMapper;
    private final BookService bookService;

    public boolean toggle(Long userId, Long bookId) {
        Book book = bookMapper.selectById(bookId);
        if (book == null) {
            throw new BusinessException(404, "书籍不存在");
        }
        Favorite exists = favoriteMapper.selectOne(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getUserId, userId).eq(Favorite::getBookId, bookId));
        if (exists != null) {
            favoriteMapper.deleteById(exists.getId());
            return false;
        }
        Favorite favorite = new Favorite();
        favorite.setUserId(userId);
        favorite.setBookId(bookId);
        favoriteMapper.insert(favorite);
        return true;
    }

    public boolean isFavorited(Long userId, Long bookId) {
        return favoriteMapper.selectCount(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getUserId, userId).eq(Favorite::getBookId, bookId)) > 0;
    }

    public List<BookVO> list(Long userId) {
        List<Long> bookIds = favoriteMapper.selectList(new LambdaQueryWrapper<Favorite>()
                        .eq(Favorite::getUserId, userId).orderByDesc(Favorite::getCreatedAt))
                .stream().map(Favorite::getBookId).toList();
        return bookService.byIds(bookIds, userId);
    }
}
