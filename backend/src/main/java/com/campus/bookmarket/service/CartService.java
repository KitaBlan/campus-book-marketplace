package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.entity.Book;
import com.campus.bookmarket.entity.Cart;
import com.campus.bookmarket.mapper.BookMapper;
import com.campus.bookmarket.mapper.CartMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
public class CartService {

    private final CartMapper cartMapper;
    private final BookMapper bookMapper;

    public void add(Long userId, Long bookId) {
        Book book = bookMapper.selectById(bookId);
        if (book == null) {
            throw new BusinessException(404, "书籍不存在");
        }
        if (book.getSellerId().equals(userId)) {
            throw new BusinessException("不能把自己发布的书籍加入购物车");
        }
        if (!"approved".equals(book.getStatus())) {
            throw new BusinessException("书籍已售出或未上架，无法加入购物车");
        }
        if (cartMapper.selectCount(new LambdaQueryWrapper<Cart>()
                .eq(Cart::getUserId, userId).eq(Cart::getBookId, bookId)) > 0) {
            throw new BusinessException("该书已在购物车中");
        }
        Cart cart = new Cart();
        cart.setUserId(userId);
        cart.setBookId(bookId);
        cart.setSelected(1);
        cartMapper.insert(cart);
    }

    public void remove(Long userId, Long bookId) {
        cartMapper.delete(new LambdaQueryWrapper<Cart>()
                .eq(Cart::getUserId, userId).eq(Cart::getBookId, bookId));
    }

    public void updateSelected(Long userId, Long bookId, boolean selected) {
        Cart cart = cartMapper.selectOne(new LambdaQueryWrapper<Cart>()
                .eq(Cart::getUserId, userId).eq(Cart::getBookId, bookId));
        if (cart == null) {
            throw new BusinessException(404, "购物车中不存在该书");
        }
        cart.setSelected(selected ? 1 : 0);
        cartMapper.updateById(cart);
    }

    public long count(Long userId) {
        return cartMapper.selectCount(new LambdaQueryWrapper<Cart>().eq(Cart::getUserId, userId));
    }

    public List<Map<String, Object>> list(Long userId) {
        List<Cart> carts = cartMapper.selectList(new LambdaQueryWrapper<Cart>()
                .eq(Cart::getUserId, userId).orderByDesc(Cart::getCreatedAt));
        if (carts.isEmpty()) {
            return List.of();
        }
        Map<Long, Book> books = new HashMap<>();
        bookMapper.selectBatchIds(carts.stream().map(Cart::getBookId).toList())
                .forEach(b -> books.put(b.getId(), b));
        List<Map<String, Object>> result = new ArrayList<>();
        for (Cart cart : carts) {
            Book book = books.get(cart.getBookId());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("cartId", cart.getId());
            item.put("bookId", cart.getBookId());
            item.put("selected", cart.getSelected());
            item.put("book", book);
            boolean available = book != null && "approved".equals(book.getStatus())
                    && !book.getSellerId().equals(userId);
            item.put("available", available);
            if (book != null && !available) {
                item.put("unavailableReason", "sold".equals(book.getStatus()) ? "已售出"
                        : "off_shelf".equals(book.getStatus()) ? "已下架" : "不可购买");
            }
            result.add(item);
        }
        return result;
    }

    public void clear(Long userId, List<Long> bookIds) {
        if (bookIds == null || bookIds.isEmpty()) {
            return;
        }
        cartMapper.delete(new LambdaQueryWrapper<Cart>()
                .eq(Cart::getUserId, userId).in(Cart::getBookId, bookIds));
    }
}
