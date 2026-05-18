package com.campusbook.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbook.common.BusinessException;
import com.campusbook.entity.Book;
import com.campusbook.entity.Favorite;
import com.campusbook.mapper.BookMapper;
import com.campusbook.mapper.FavoriteMapper;
import com.campusbook.service.FavoriteService;
import com.campusbook.vo.BookVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FavoriteServiceImpl implements FavoriteService {

    private final FavoriteMapper favoriteMapper;
    private final BookMapper bookMapper;

    @Override
    @Transactional
    public void addFavorite(Long userId, Long bookId) {
        Book book = bookMapper.selectById(bookId);
        if (book == null || Integer.valueOf(1).equals(book.getDeleted())) {
            throw new BusinessException(404, "书籍不存在");
        }
        if (!"approved".equals(book.getStatus())) {
            throw new BusinessException(400, "该书籍暂未上架，无法收藏");
        }
        if (book.getUserId().equals(userId)) {
            throw new BusinessException(400, "不能收藏自己的书籍");
        }

        Favorite existing = favoriteMapper.findByUserIdAndBookId(userId, bookId);
        if (existing != null) {
            throw new BusinessException(400, "已收藏该书籍");
        }

        Favorite favorite = new Favorite();
        favorite.setUserId(userId);
        favorite.setBookId(bookId);
        favoriteMapper.insert(favorite);

        bookMapper.incrementFavCount(bookId);
    }

    @Override
    @Transactional
    public void removeFavorite(Long userId, Long bookId) {
        Favorite existing = favoriteMapper.findByUserIdAndBookId(userId, bookId);
        if (existing == null) {
            throw new BusinessException(400, "未收藏该书籍");
        }

        favoriteMapper.deleteByUserIdAndBookId(userId, bookId);

        bookMapper.decrementFavCount(bookId);
    }

    @Override
    public boolean isFavorited(Long userId, Long bookId) {
        return favoriteMapper.findByUserIdAndBookId(userId, bookId) != null;
    }

    @Override
    public IPage<BookVO> getUserFavorites(Long userId, int page, int pageSize) {
        Page<BookVO> pageObj = new Page<>(page, pageSize);
        return bookMapper.selectFavoriteBooks(pageObj, userId);
    }
}
