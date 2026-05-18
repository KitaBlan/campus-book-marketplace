package com.campusbook.service;

import com.campusbook.entity.Cart;

import java.util.List;
import java.util.Map;

public interface CartService {
    void addToCart(Long userId, Long bookId);
    void removeFromCart(Long userId, Long bookId);
    List<Map<String, Object>> getCart(Long userId);
    void clearCart(Long userId);
}
