package com.campusbook.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campusbook.entity.Favorite;
import com.campusbook.vo.BookVO;

import java.util.List;

public interface FavoriteService {
    void addFavorite(Long userId, Long bookId);
    void removeFavorite(Long userId, Long bookId);
    boolean isFavorited(Long userId, Long bookId);
    IPage<BookVO> getUserFavorites(Long userId, int page, int pageSize);
}
