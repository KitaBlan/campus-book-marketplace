package com.campus.bookmarket;

import com.campus.bookmarket.entity.Book;
import com.campus.bookmarket.entity.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 并列排序确定性：分类统计在计数并列时按分类 id 兜底，书籍价格排序在价格并列时按书籍 id 兜底。
 */
class DeterministicOrderingTest extends IntegrationTestSupport {

    private static final int CATEGORY_ID_START = 9201;
    private static final int CATEGORY_ID_END = 9209;

    @AfterEach
    void cleanTestCategories() {
        jdbc.update("DELETE FROM book_category WHERE id BETWEEN " + CATEGORY_ID_START + " AND " + CATEGORY_ID_END);
    }

    @Test
    void categoryDistributionTieBreaksByCategoryId() {
        seedParentCategory();
        User seller = newUser("USER");
        List<String> names = new ArrayList<>();
        // 9 个二级分类各 1 本已通过书籍，形成 9 路并列计数。
        for (int id = CATEGORY_ID_START; id <= CATEGORY_ID_END; id++) {
            String name = unique("并列分类");
            names.add(name);
            jdbc.update("INSERT INTO book_category(id,name,parent_id,sort,status) VALUES(?,?,?,?,1)",
                    id, name, 9000, id - CATEGORY_ID_START + 1);
            Book book = newBook(seller.getId(), "并列书籍" + id);
            jdbc.update("UPDATE book SET category_id=? WHERE id=?", id, book.getId());
        }

        List<Map<String, Object>> first = bookMapper.categoryDistribution();
        List<Map<String, Object>> second = bookMapper.categoryDistribution();

        assertThat(rowNames(first)).containsExactlyElementsOf(rowNames(second));

        Map<String, Integer> idByName = categoryIds();
        long previousValue = Long.MAX_VALUE;
        int previousId = Integer.MIN_VALUE;
        for (Map<String, Object> row : first) {
            String name = String.valueOf(row.get("name"));
            long value = ((Number) row.get("value")).longValue();
            Integer id = idByName.get(name);
            assertThat(id).as("分类 %s 应存在于 book_category", name).isNotNull();
            assertThat(value).as("计数应按降序排列").isLessThanOrEqualTo(previousValue);
            if (value == previousValue) {
                assertThat(id).as("计数并列时分类 id 应升序排列").isGreaterThan(previousId);
            }
            previousValue = value;
            previousId = id;
        }
    }

    @Test
    void bookPriceSortTieBreaksByBookId() throws Exception {
        User seller = newUser("USER");
        Book lowFirst = newBook(seller.getId(), "低价书A");
        Book lowSecond = newBook(seller.getId(), "低价书B");
        Book highFirst = newBook(seller.getId(), "高价书A");
        Book highSecond = newBook(seller.getId(), "高价书B");
        updatePrice(lowFirst, "12.00");
        updatePrice(lowSecond, "12.00");
        updatePrice(highFirst, "30.00");
        updatePrice(highSecond, "30.00");

        List<Long> asc = listIds("price_asc");
        assertThat(asc).containsExactly(lowFirst.getId(), lowSecond.getId(), highFirst.getId(), highSecond.getId());
        assertThat(listIds("price_asc")).containsExactlyElementsOf(asc);

        List<Long> desc = listIds("price_desc");
        assertThat(desc).containsExactly(highFirst.getId(), highSecond.getId(), lowFirst.getId(), lowSecond.getId());
        assertThat(listIds("price_desc")).containsExactlyElementsOf(desc);
    }

    private void seedParentCategory() {
        jdbc.update("INSERT IGNORE INTO book_category(id,name,parent_id,sort,status) VALUES(9000,'教材',0,1,1)");
    }

    private void updatePrice(Book book, String price) {
        book.setPrice(new BigDecimal(price));
        bookMapper.updateById(book);
    }

    private Map<String, Integer> categoryIds() {
        Map<String, Integer> result = new HashMap<>();
        jdbc.query("SELECT id,name FROM book_category", rs -> {
            result.put(rs.getString("name"), rs.getInt("id"));
        });
        return result;
    }

    private List<String> rowNames(List<Map<String, Object>> rows) {
        return rows.stream().map(row -> String.valueOf(row.get("name"))).toList();
    }

    private List<Long> listIds(String sort) throws Exception {
        String body = mvc.perform(get("/api/book/list")
                        .param("sort", sort)
                        .param("size", "50"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<Long> ids = new ArrayList<>();
        json.readTree(body).path("data").path("records").forEach(node -> ids.add(node.path("id").asLong()));
        return ids;
    }
}
