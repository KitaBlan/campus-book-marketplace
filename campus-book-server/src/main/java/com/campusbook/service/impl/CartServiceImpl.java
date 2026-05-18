package com.campusbook.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusbook.common.BusinessException;
import com.campusbook.entity.Book;
import com.campusbook.entity.Cart;
import com.campusbook.mapper.BookMapper;
import com.campusbook.mapper.CartMapper;
import com.campusbook.service.CartService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CartServiceImpl implements CartService {

    private final CartMapper cartMapper;
    private final BookMapper bookMapper;

    @Override
    @Transactional
    public void addToCart(Long userId, Long bookId) {
        Book book = bookMapper.selectById(bookId);
        if (book == null || Integer.valueOf(1).equals(book.getDeleted())) {
            throw new BusinessException(404, "书籍不存在");
        }
        if (!"approved".equals(book.getStatus())) {
            throw new BusinessException(400, "该书籍暂未上架");
        }
        if (book.getUserId().equals(userId)) {
            throw new BusinessException(400, "不能将自己的书籍加入购物车");
        }

        // Check if already in cart
        LambdaQueryWrapper<Cart> wrapper = new LambdaQueryWrapper<Cart>()
                .eq(Cart::getUserId, userId)
                .eq(Cart::getBookId, bookId);
        if (cartMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(400, "该书籍已在购物车中");
        }

        Cart cart = new Cart();
        cart.setUserId(userId);
        cart.setBookId(bookId);
        cartMapper.insert(cart);
    }

    @Override
    @Transactional
    public void removeFromCart(Long userId, Long bookId) {
        LambdaQueryWrapper<Cart> wrapper = new LambdaQueryWrapper<Cart>()
                .eq(Cart::getUserId, userId)
                .eq(Cart::getBookId, bookId);
        cartMapper.delete(wrapper);
    }

    @Override
    public List<Map<String, Object>> getCart(Long userId) {
        List<Cart> carts = cartMapper.selectList(
                new LambdaQueryWrapper<Cart>()
                        .eq(Cart::getUserId, userId)
                        .orderByDesc(Cart::getCreateTime)
        );

        List<Map<String, Object>> result = new ArrayList<>();
        for (Cart cart : carts) {
            Map<String, Object> item = new HashMap<>();
            item.put("cartId", cart.getId());
            item.put("bookId", cart.getBookId());
            item.put("createTime", cart.getCreateTime());

            Book book = bookMapper.selectById(cart.getBookId());
            if (book != null && !Integer.valueOf(1).equals(book.getDeleted())) {
                item.put("title", book.getTitle());
                item.put("author", book.getAuthor());
                item.put("price", book.getPrice());
                item.put("coverImage", book.getCoverImage());
                item.put("conditionLevel", book.getConditionLevel());
                item.put("status", book.getStatus());
                result.add(item);
            }
        }
        return result;
    }

    @Override
    @Transactional
    public void clearCart(Long userId) {
        LambdaQueryWrapper<Cart> wrapper = new LambdaQueryWrapper<Cart>()
                .eq(Cart::getUserId, userId);
        cartMapper.delete(wrapper);
    }
}
