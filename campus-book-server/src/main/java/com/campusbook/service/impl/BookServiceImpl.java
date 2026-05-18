package com.campusbook.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbook.common.BusinessException;
import com.campusbook.dto.BookQueryDTO;
import com.campusbook.entity.Book;
import com.campusbook.entity.BookCategory;
import com.campusbook.entity.BookImage;
import com.campusbook.entity.User;
import com.campusbook.mapper.BookCategoryMapper;
import com.campusbook.mapper.BookImageMapper;
import com.campusbook.mapper.BookMapper;
import com.campusbook.mapper.UserMapper;
import com.campusbook.service.BookService;
import com.campusbook.vo.BookVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BookServiceImpl implements BookService {

    private final BookMapper bookMapper;
    private final BookImageMapper bookImageMapper;
    private final BookCategoryMapper bookCategoryMapper;
    private final UserMapper userMapper;

    @Override
    @Transactional
    public Book createBook(Long userId, Book book, List<String> imageUrls) {
        if (book.getCategoryId() != null && bookCategoryMapper.selectById(book.getCategoryId()) == null) {
            throw new BusinessException(400, "分类不存在");
        }
        book.setUserId(userId);
        book.setStatus("pending");
        book.setViewCount(0);
        book.setFavCount(0);
        bookMapper.insert(book);

        saveBookImages(book.getId(), imageUrls);

        return book;
    }

    @Override
    @Transactional
    public Book updateBook(Long bookId, Long userId, Book book, List<String> imageUrls) {
        Book existingBook = bookMapper.selectById(bookId);
        if (existingBook == null) {
            throw new BusinessException(404, "书籍不存在");
        }
        if (!existingBook.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权修改该书籍");
        }

        if (book.getTitle() != null) existingBook.setTitle(book.getTitle());
        if (book.getAuthor() != null) existingBook.setAuthor(book.getAuthor());
        if (book.getIsbn() != null) existingBook.setIsbn(book.getIsbn());
        if (book.getOriginalPrice() != null) existingBook.setOriginalPrice(book.getOriginalPrice());
        if (book.getPrice() != null) existingBook.setPrice(book.getPrice());
        if (book.getConditionLevel() != null) existingBook.setConditionLevel(book.getConditionLevel());
        if (book.getCategoryId() != null) {
            if (bookCategoryMapper.selectById(book.getCategoryId()) == null) {
                throw new BusinessException(400, "分类不存在");
            }
            existingBook.setCategoryId(book.getCategoryId());
        }
        if (book.getDescription() != null) existingBook.setDescription(book.getDescription());
        if (book.getCoverImage() != null) existingBook.setCoverImage(book.getCoverImage());
        existingBook.setStatus("pending");

        bookMapper.updateById(existingBook);
        if (imageUrls != null) {
            replaceBookImages(bookId, imageUrls);
        }
        return existingBook;
    }

    @Override
    public BookVO getBookById(Long id) {
        Book book = bookMapper.selectById(id);
        if (book == null || Integer.valueOf(1).equals(book.getDeleted())) {
            throw new BusinessException(404, "书籍不存在");
        }
        if (!canViewBook(book)) {
            throw new BusinessException(404, "书籍不存在");
        }

        bookMapper.incrementViewCount(id);
        book.setViewCount(book.getViewCount() == null ? 1 : book.getViewCount() + 1);

        return buildBookVO(book);
    }

    @Override
    public IPage<BookVO> searchBooks(BookQueryDTO dto) {
        normalizeQuery(dto);
        Page<BookVO> page = new Page<>(dto.getPage(), dto.getPageSize());
        return bookMapper.searchBooks(page, dto);
    }

    @Override
    public void updateStatus(Long bookId, Long userId, String status) {
        Book book = bookMapper.selectById(bookId);
        if (book == null) {
            throw new BusinessException(404, "书籍不存在");
        }
        if (!book.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权操作该书籍");
        }

        if ("approved".equals(status)) {
            if (!"off_shelf".equals(book.getStatus())) {
                throw new BusinessException(400, "只能将已下架的书籍重新上架");
            }
        } else if (!"off_shelf".equals(status)) {
            throw new BusinessException(400, "无效的状态变更");
        }

        book.setStatus(status);
        bookMapper.updateById(book);
    }

    @Override
    @Transactional
    public void deleteBook(Long bookId, Long userId) {
        Book book = bookMapper.selectById(bookId);
        if (book == null) {
            throw new BusinessException(404, "书籍不存在");
        }
        if (!book.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权删除该书籍");
        }

        bookMapper.deleteById(bookId);
        bookImageMapper.delete(new LambdaQueryWrapper<BookImage>().eq(BookImage::getBookId, bookId));
    }

    @Override
    public IPage<Book> getMyBooks(Long userId, int page, int pageSize) {
        Page<Book> pageObj = new Page<>(page, pageSize);
        return bookMapper.selectPage(pageObj,
                new LambdaQueryWrapper<Book>()
                        .eq(Book::getUserId, userId)
                        .orderByDesc(Book::getCreateTime)
        );
    }

    private BookVO buildBookVO(Book book) {
        BookVO vo = new BookVO();
        BeanUtils.copyProperties(book, vo);

        // Get seller info
        User seller = userMapper.selectById(book.getUserId());
        if (seller != null) {
            vo.setSellerName(seller.getNickname());
            vo.setSellerAvatar(seller.getAvatar());
            vo.setSellerCreditScore(seller.getCreditScore());
        }

        // Get category name
        BookCategory category = bookCategoryMapper.selectById(book.getCategoryId());
        if (category != null) {
            vo.setCategoryName(category.getName());
        }

        // Get image urls
        List<BookImage> images = bookImageMapper.findByBookId(book.getId());
        vo.setImageUrls(images.stream().map(BookImage::getImageUrl).collect(Collectors.toList()));

        return vo;
    }

    private void replaceBookImages(Long bookId, List<String> imageUrls) {
        bookImageMapper.delete(new LambdaQueryWrapper<BookImage>().eq(BookImage::getBookId, bookId));
        saveBookImages(bookId, imageUrls);
    }

    private void saveBookImages(Long bookId, List<String> imageUrls) {
        if (imageUrls == null || imageUrls.isEmpty()) {
            return;
        }
        int sortOrder = 0;
        for (String imageUrl : imageUrls) {
            if (imageUrl == null || imageUrl.trim().isEmpty()) {
                continue;
            }
            BookImage image = new BookImage();
            image.setBookId(bookId);
            image.setImageUrl(imageUrl.trim());
            image.setSortOrder(sortOrder++);
            bookImageMapper.insert(image);
        }
    }

    private boolean canViewBook(Book book) {
        if ("approved".equals(book.getStatus())) {
            return true;
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Long currentUserId)) {
            return false;
        }
        boolean isAdmin = auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return isAdmin || book.getUserId().equals(currentUserId);
    }

    private void normalizeQuery(BookQueryDTO dto) {
        if (dto.getPage() == null || dto.getPage() < 1) {
            dto.setPage(1);
        }
        if (dto.getPageSize() == null || dto.getPageSize() < 1) {
            dto.setPageSize(10);
        }
        if (dto.getPageSize() > 100) {
            dto.setPageSize(100);
        }
        if (dto.getMinPrice() != null && dto.getMaxPrice() != null
                && dto.getMinPrice().compareTo(dto.getMaxPrice()) > 0) {
            throw new BusinessException(400, "最低价格不能高于最高价格");
        }
    }
}
