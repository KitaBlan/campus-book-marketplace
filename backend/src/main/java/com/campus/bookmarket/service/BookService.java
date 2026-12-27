package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.common.PageResult;
import com.campus.bookmarket.dto.BookRequest;
import com.campus.bookmarket.dto.BookVO;
import com.campus.bookmarket.entity.*;
import com.campus.bookmarket.mapper.*;
import com.campus.bookmarket.util.MaskUtil;
import com.campus.bookmarket.util.SafeText;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BookService {

    private final BookMapper bookMapper;
    private final BookImageMapper bookImageMapper;
    private final BookCategoryMapper categoryMapper;
    private final FavoriteMapper favoriteMapper;
    private final BookViewLogMapper bookViewLogMapper;
    private final UserMapper userMapper;
    private final ReviewMapper reviewMapper;
    private final NotificationService notificationService;
    private final ModerationService moderationService;
    private final FileStorageService fileStorageService;
    private final PlatformTransactionManager transactionManager;

    @Transactional
    public Long publish(Long sellerId, BookRequest req) {
        requireActiveSeller(sellerId);
        Book book = new Book();
        apply(book, req);
        book.setSellerId(sellerId);
        book.setStatus("pending");
        book.setViewCount(0);
        book.setVersion(0);
        List<String> images = normalizeImages(req, sellerId);
        book.setCoverImage(images.isEmpty() ? null : images.get(0));
        bookMapper.insert(book);
        saveImages(book.getId(), images);
        notificationService.create(sellerId, "书籍已提交审核",
                "《" + book.getTitle() + "》已提交，管理员审核通过后将在首页展示。", "audit", book.getId());
        return book.getId();
    }

    @Transactional
    public void update(Long sellerId, Long bookId, BookRequest req) {
        requireActiveSeller(sellerId);
        Book book = getOwned(sellerId, bookId);
        if ("sold".equals(book.getStatus())) {
            throw new BusinessException("已售出的书籍不能编辑");
        }
        apply(book, req);
        List<String> images = normalizeImages(req, sellerId);
        if (!images.isEmpty()) {
            book.setCoverImage(images.get(0));
        }
        // 编辑后重新进入待审核
        book.setStatus("pending");
        book.setRejectReason(null);
        bookMapper.updateById(book);
        bookImageMapper.delete(new LambdaQueryWrapper<BookImage>().eq(BookImage::getBookId, bookId));
        saveImages(bookId, images);
    }

    private void apply(Book book, BookRequest req) {
        book.setTitle(SafeText.cleanAndTrim(req.getTitle()));
        book.setAuthor(SafeText.cleanAndTrim(req.getAuthor()));
        book.setIsbn(SafeText.cleanAndTrim(req.getIsbn()));
        book.setPublisher(SafeText.cleanAndTrim(req.getPublisher()));
        book.setMajor(SafeText.cleanAndTrim(req.getMajor()));
        book.setCourse(SafeText.cleanAndTrim(req.getCourse()));
        book.setOriginalPrice(req.getOriginalPrice());
        book.setPrice(req.getPrice());
        book.setConditionLevel(req.getConditionLevel());
        book.setCategoryId(req.getCategoryId());
        book.setDescription(SafeText.clean(req.getDescription()));
        BookCategory category = categoryMapper.selectById(req.getCategoryId());
        if (category == null || category.getParentId() == 0) {
            throw new BusinessException("请选择二级分类");
        }
        // 标题 + 描述纳入敏感词审核：高危直接拒绝，中危留痕后交由管理员审核。
        ModerationService.Result moderation = moderationService.checkForReview(
                book.getTitle() + " " + (book.getDescription() == null ? "" : book.getDescription()));
        if (moderation.action() == ModerationService.Action.REJECT) {
            throw new BusinessException(400, "书籍标题或描述包含违规内容，已被拦截");
        }
        book.setModerationLevel(moderation.maxLevel());
        book.setModerationNote(moderation.hits().isEmpty() ? null
                : "命中敏感词 " + moderation.hits().size() + " 个");
    }

    private List<String> normalizeImages(BookRequest req, Long sellerId) {
        List<String> images = req.getImages() == null ? List.of()
                : req.getImages().stream().filter(StringUtils::hasText).limit(9).toList();
        for (String url : images) {
            fileStorageService.requireApproved(sellerId, url);
        }
        return images;
    }

    private void saveImages(Long bookId, List<String> images) {
        int sort = 1;
        for (String url : images) {
            BookImage img = new BookImage();
            img.setBookId(bookId);
            img.setUrl(url);
            img.setSort(sort++);
            bookImageMapper.insert(img);
        }
    }

    public Book getBook(Long id) {
        Book book = bookMapper.selectById(id);
        if (book == null) {
            throw new BusinessException(404, "书籍不存在");
        }
        return book;
    }

    private Book getOwned(Long sellerId, Long bookId) {
        Book book = getBook(bookId);
        if (!book.getSellerId().equals(sellerId)) {
            throw new BusinessException(403, "无权操作他人发布的书籍");
        }
        return book;
    }

    /** 锁卖家 user 行并校验可用：注销提交后不能再发布/编辑/审核通过。 */
    private User requireActiveSeller(Long sellerId) {
        User seller = userMapper.selectForUpdate(sellerId);
        if (seller == null || seller.getStatus() == null || seller.getStatus() != 1) {
            throw new BusinessException(403, "账号已注销或不可用，无法操作书籍");
        }
        return seller;
    }

    public BookVO detail(Long bookId, Long viewerId) {
        Book book = getBook(bookId);
        boolean owner = viewerId != null && viewerId.equals(book.getSellerId());
        if (!owner && !"approved".equals(book.getStatus()) && !"sold".equals(book.getStatus())) {
            throw new BusinessException(404, "书籍不存在或未上架");
        }
        bookMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Book>()
                .eq(Book::getId, bookId).setSql("view_count = view_count + 1"));
        try {
            BookViewLog log = new BookViewLog();
            log.setUserId(viewerId);
            log.setBookId(bookId);
            bookViewLogMapper.insert(log);
        } catch (Exception ignored) {
        }
        book.setViewCount(book.getViewCount() == null ? 1 : book.getViewCount() + 1);
        BookVO vo = BookVO.from(book);
        fillCategory(vo);
        fillSeller(vo);
        vo.setImages(bookImageMapper.selectList(new LambdaQueryWrapper<BookImage>()
                        .eq(BookImage::getBookId, bookId).orderByAsc(BookImage::getSort))
                .stream().map(BookImage::getUrl).toList());
        if (vo.getImages().isEmpty() && StringUtils.hasText(book.getCoverImage())) {
            vo.setImages(List.of(book.getCoverImage()));
        }
        vo.setOwner(owner);
        vo.setFavorited(viewerId != null && favoriteMapper.selectCount(
                new LambdaQueryWrapper<Favorite>()
                        .eq(Favorite::getUserId, viewerId).eq(Favorite::getBookId, bookId)) > 0);
        return vo;
    }

    public PageResult<BookVO> search(String keyword, String isbn, String major, String course,
                                     Integer categoryId, java.math.BigDecimal minPrice, java.math.BigDecimal maxPrice,
                                     Integer conditionLevel, String sort, int page, int size, Long viewerId) {
        LambdaQueryWrapper<Book> qw = new LambdaQueryWrapper<>();
        qw.eq(Book::getStatus, "approved");
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            qw.and(w -> w.like(Book::getTitle, kw).or().like(Book::getAuthor, kw)
                    .or().like(Book::getIsbn, kw).or().like(Book::getDescription, kw));
        }
        if (StringUtils.hasText(isbn)) {
            qw.like(Book::getIsbn, isbn.trim());
        }
        if (StringUtils.hasText(major)) {
            qw.like(Book::getMajor, major.trim());
        }
        if (StringUtils.hasText(course)) {
            qw.like(Book::getCourse, course.trim());
        }
        if (categoryId != null && categoryId > 0) {
            List<Integer> ids = childCategoryIds(categoryId);
            qw.in(Book::getCategoryId, ids);
        }
        if (minPrice != null) {
            qw.ge(Book::getPrice, minPrice);
        }
        if (maxPrice != null) {
            qw.le(Book::getPrice, maxPrice);
        }
        if (conditionLevel != null && conditionLevel >= 1 && conditionLevel <= 5) {
            qw.ge(Book::getConditionLevel, conditionLevel);
        }
        switch (sort == null ? "latest" : sort) {
            case "price_asc" -> qw.orderByAsc(Book::getPrice).orderByAsc(Book::getId);
            case "price_desc" -> qw.orderByDesc(Book::getPrice).orderByAsc(Book::getId);
            case "popular" -> qw.orderByDesc(Book::getViewCount);
            default -> qw.orderByDesc(Book::getCreatedAt);
        }
        Page<Book> p = bookMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.of(enrich(p.getRecords(), viewerId), p.getTotal(), page, size);
    }

    private List<Integer> childCategoryIds(Integer categoryId) {
        BookCategory category = categoryMapper.selectById(categoryId);
        if (category == null) {
            return List.of(categoryId);
        }
        if (category.getParentId() != 0) {
            return List.of(categoryId);
        }
        List<Integer> ids = categoryMapper.selectList(new LambdaQueryWrapper<BookCategory>()
                        .eq(BookCategory::getParentId, categoryId))
                .stream().map(BookCategory::getId).collect(Collectors.toList());
        ids.add(categoryId);
        return ids;
    }

    public List<BookVO> hot(int limit) {
        List<Book> books = bookMapper.selectList(new LambdaQueryWrapper<Book>()
                .eq(Book::getStatus, "approved").orderByDesc(Book::getViewCount)
                .last("LIMIT " + Math.max(1, Math.min(limit, 20))));
        return enrich(books, null);
    }

    public PageResult<BookVO> myBooks(Long sellerId, int page, int size, String status) {
        LambdaQueryWrapper<Book> qw = new LambdaQueryWrapper<Book>()
                .eq(Book::getSellerId, sellerId).orderByDesc(Book::getCreatedAt);
        if (StringUtils.hasText(status)) {
            qw.eq(Book::getStatus, status);
        }
        Page<Book> p = bookMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.of(enrich(p.getRecords(), sellerId), p.getTotal(), page, size);
    }

    public void offShelf(Long sellerId, Long bookId) {
        Book book = getOwned(sellerId, bookId);
        if (!"approved".equals(book.getStatus())) {
            throw new BusinessException("当前状态不可下架");
        }
        book.setStatus("off_shelf");
        bookMapper.updateById(book);
    }

    public void delete(Long sellerId, Long bookId) {
        Book book = getOwned(sellerId, bookId);
        if ("sold".equals(book.getStatus())) {
            throw new BusinessException("已售出的书籍不能删除");
        }
        bookMapper.deleteById(bookId);
    }

    public PageResult<BookVO> adminList(int page, int size, String status, String keyword) {
        LambdaQueryWrapper<Book> qw = new LambdaQueryWrapper<Book>().orderByDesc(Book::getCreatedAt);
        if (StringUtils.hasText(status)) {
            if ("audited".equals(status)) {
                qw.in(Book::getStatus, List.of("approved", "rejected", "off_shelf"));
            } else {
                qw.eq(Book::getStatus, status);
            }
        }
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(Book::getTitle, keyword).or().like(Book::getAuthor, keyword));
        }
        Page<Book> p = bookMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.of(enrich(p.getRecords(), null), p.getTotal(), page, size);
    }

    @Transactional
    public void audit(Long adminId, Long bookId, String action, String reason) {
        Book book = getBook(bookId);
        switch (action) {
            case "approve" -> {
                if (!"pending".equals(book.getStatus()) && !"rejected".equals(book.getStatus())) {
                    throw new BusinessException("仅待审核或已驳回的书籍可通过审核");
                }
                User seller = userMapper.selectForUpdate(book.getSellerId());
                if (seller == null || seller.getStatus() == null || seller.getStatus() != 1) {
                    // 卖家已注销：不通过审核，并在独立事务里置为下架（避免随本事务回滚）。
                    offShelfDeletedSellerBook(book);
                    throw new BusinessException(409, "卖家账号已注销，不能通过审核，书籍已置为下架");
                }
                book.setStatus("approved");
                book.setRejectReason(null);
                notificationService.create(book.getSellerId(), "书籍审核通过",
                        "《" + book.getTitle() + "》已通过审核，正在首页展示。", "audit", bookId);
            }
            case "reject" -> {
                if (!"pending".equals(book.getStatus())) {
                    throw new BusinessException("仅待审核的书籍可驳回");
                }
                if (!StringUtils.hasText(reason)) {
                    throw new BusinessException("驳回时必须填写原因");
                }
                book.setStatus("rejected");
                book.setRejectReason(SafeText.cleanAndTrim(reason));
                notificationService.create(book.getSellerId(), "书籍审核未通过",
                        "《" + book.getTitle() + "》未通过审核，原因：" + reason, "audit", bookId);
            }
            case "republish" -> {
                // 先锁卖家并校验：已注销卖家即使书是 approved 脏数据，也强制下架并拒绝。
                User seller = userMapper.selectForUpdate(book.getSellerId());
                if (seller == null || seller.getStatus() == null || seller.getStatus() != 1) {
                    offShelfDeletedSellerBook(book);
                    throw new BusinessException(409, "卖家账号已注销，不能重新上架，书籍已置为下架");
                }
                if (!"off_shelf".equals(book.getStatus()) && !"rejected".equals(book.getStatus())) {
                    throw new BusinessException("仅已下架或已驳回的书籍可重新上架");
                }
                book.setStatus("approved");
                book.setRejectReason(null);
                notificationService.create(book.getSellerId(), "书籍已重新上架",
                        "《" + book.getTitle() + "》已被管理员重新上架。", "audit", bookId);
            }
            default -> throw new BusinessException("审核动作不合法");
        }
        bookMapper.updateById(book);
    }

    /** 独立事务：卖家已注销时强制下架，保证审核拒绝后书籍状态一致。 */
    private void offShelfDeletedSellerBook(Book book) {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        tx.executeWithoutResult(status -> {
            book.setStatus("off_shelf");
            book.setRejectReason("卖家账号已注销，已自动下架");
            bookMapper.updateById(book);
        });
    }

    public List<BookVO> byIds(List<Long> ids, Long viewerId) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<Book> books = bookMapper.selectBatchIds(ids);
        Map<Long, Book> map = new HashMap<>();
        books.forEach(b -> map.put(b.getId(), b));
        List<Book> ordered = ids.stream().map(map::get).filter(Objects::nonNull).toList();
        return enrich(ordered, viewerId);
    }

    private List<BookVO> enrich(List<Book> books, Long viewerId) {
        if (books.isEmpty()) {
            return List.of();
        }
        Set<Long> sellerIds = books.stream().map(Book::getSellerId).collect(Collectors.toSet());
        Map<Long, User> sellers = userMapper.selectBatchIds(sellerIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u));
        Set<Integer> categoryIds = books.stream().map(Book::getCategoryId).collect(Collectors.toSet());
        Map<Integer, String> categories = categoryMapper.selectBatchIds(categoryIds).stream()
                .collect(Collectors.toMap(BookCategory::getId, BookCategory::getName));
        Map<Long, List<String>> images = new HashMap<>();
        if (!books.isEmpty()) {
            List<Long> ids = books.stream().map(Book::getId).toList();
            bookImageMapper.selectList(new LambdaQueryWrapper<BookImage>()
                            .in(BookImage::getBookId, ids).orderByAsc(BookImage::getSort))
                    .forEach(img -> images.computeIfAbsent(img.getBookId(), k -> new ArrayList<>()).add(img.getUrl()));
        }
        Set<Long> favorites = new HashSet<>();
        if (viewerId != null) {
            favoriteMapper.selectList(new LambdaQueryWrapper<Favorite>()
                            .eq(Favorite::getUserId, viewerId)
                            .in(Favorite::getBookId, books.stream().map(Book::getId).toList()))
                    .forEach(f -> favorites.add(f.getBookId()));
        }
        List<BookVO> result = new ArrayList<>();
        for (Book book : books) {
            BookVO vo = BookVO.from(book);
            vo.setCategoryName(categories.get(book.getCategoryId()));
            vo.setImages(images.getOrDefault(book.getId(), List.of()));
            User seller = sellers.get(book.getSellerId());
            if (seller != null) {
                vo.setSellerNickname(seller.getNickname());
                vo.setSellerAvatar(seller.getAvatar());
                vo.setSellerCreditScore(seller.getCreditScore());
                vo.setSellerPhoneMasked(MaskUtil.phone(seller.getPhone()));
            }
            vo.setOwner(viewerId != null && viewerId.equals(book.getSellerId()));
            vo.setFavorited(favorites.contains(book.getId()));
            result.add(vo);
        }
        return result;
    }

    private void fillCategory(BookVO vo) {
        BookCategory category = categoryMapper.selectById(vo.getCategoryId());
        vo.setCategoryName(category == null ? null : category.getName());
    }

    private void fillSeller(BookVO vo) {
        User seller = userMapper.selectById(vo.getSellerId());
        if (seller == null) {
            return;
        }
        vo.setSellerNickname(seller.getNickname());
        vo.setSellerAvatar(seller.getAvatar());
        vo.setSellerCreditScore(seller.getCreditScore());
        vo.setSellerPhoneMasked(MaskUtil.phone(seller.getPhone()));
        vo.setSellerBookCount(Math.toIntExact(bookMapper.selectCount(
                new LambdaQueryWrapper<Book>().eq(Book::getSellerId, seller.getId()).eq(Book::getStatus, "approved"))));
        vo.setSellerReviewCount(Math.toIntExact(reviewMapper.selectCount(
                new LambdaQueryWrapper<Review>().eq(Review::getToUserId, seller.getId()))));
    }
}
