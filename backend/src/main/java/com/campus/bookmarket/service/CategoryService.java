package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.dto.CategoryRequest;
import com.campus.bookmarket.entity.Book;
import com.campus.bookmarket.entity.BookCategory;
import com.campus.bookmarket.mapper.BookCategoryMapper;
import com.campus.bookmarket.mapper.BookMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final BookCategoryMapper categoryMapper;
    private final BookMapper bookMapper;

    public List<Map<String, Object>> tree() {
        List<BookCategory> all = categoryMapper.selectList(new LambdaQueryWrapper<BookCategory>()
                .eq(BookCategory::getStatus, 1)
                .orderByAsc(BookCategory::getSort));
        Map<Integer, List<BookCategory>> children = new LinkedHashMap<>();
        List<BookCategory> parents = new ArrayList<>();
        for (BookCategory c : all) {
            if (c.getParentId() == 0) {
                parents.add(c);
            } else {
                children.computeIfAbsent(c.getParentId(), k -> new ArrayList<>()).add(c);
            }
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (BookCategory parent : parents) {
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("id", parent.getId());
            node.put("name", parent.getName());
            node.put("icon", parent.getIcon());
            List<Map<String, Object>> childNodes = new ArrayList<>();
            for (BookCategory child : children.getOrDefault(parent.getId(), List.of())) {
                Map<String, Object> c = new LinkedHashMap<>();
                c.put("id", child.getId());
                c.put("name", child.getName());
                childNodes.add(c);
            }
            node.put("children", childNodes);
            result.add(node);
        }
        return result;
    }

    public List<BookCategory> all() {
        return categoryMapper.selectList(new LambdaQueryWrapper<BookCategory>()
                .orderByAsc(BookCategory::getParentId).orderByAsc(BookCategory::getSort));
    }

    public void save(CategoryRequest req) {
        BookCategory category = new BookCategory();
        category.setName(req.getName());
        category.setParentId(req.getParentId() == null ? 0 : req.getParentId());
        category.setSort(req.getSort() == null ? 0 : req.getSort());
        category.setIcon(req.getIcon());
        category.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        if (req.getId() != null) {
            BookCategory exists = categoryMapper.selectById(req.getId());
            if (exists == null) {
                throw new BusinessException(404, "分类不存在");
            }
            category.setId(req.getId());
            categoryMapper.updateById(category);
        } else {
            categoryMapper.insert(category);
        }
    }

    public void delete(Integer id) {
        if (categoryMapper.selectCount(new LambdaQueryWrapper<BookCategory>()
                .eq(BookCategory::getParentId, id)) > 0) {
            throw new BusinessException("存在子分类，无法删除");
        }
        if (bookMapper.selectCount(new LambdaQueryWrapper<Book>().eq(Book::getCategoryId, id)) > 0) {
            throw new BusinessException("该分类下存在书籍，无法删除");
        }
        categoryMapper.deleteById(id);
    }
}
