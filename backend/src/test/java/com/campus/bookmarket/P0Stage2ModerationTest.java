package com.campus.bookmarket;

import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.dto.ReportRequest;
import com.campus.bookmarket.entity.Book;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.service.FileStorageService;
import com.campus.bookmarket.service.ReportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 阶段二：图片审核 adapter + 管理员放行队列，举报描述纳入审核。 */
class P0Stage2ModerationTest extends IntegrationTestSupport {

    @Autowired
    private FileStorageService fileStorageService;
    @Autowired
    private ReportService reportService;

    @Test
    void manualReviewImageCanBeApprovedOnlyOnceByAdmin() throws Exception {
        User user = newUser("USER");
        User admin = newUser("ADMIN");
        byte[] png = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        MockMultipartFile file = new MockMultipartFile("file", "加微信转账截图.png", "image/png", png);
        mvc.perform(multipart("/api/upload/image").file(file).param("scene", "book")
                        .header("Authorization", "Bearer " + token(user)))
                .andExpect(status().isOk());

        Long assetId = jdbc.queryForObject("SELECT id FROM moderation_asset WHERE user_id=? ORDER BY id DESC LIMIT 1",
                Long.class, user.getId());
        assertThat(jdbc.queryForObject("SELECT status FROM moderation_asset WHERE id=?", String.class, assetId))
                .isEqualTo("pending");

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/admin/moderation/assets").param("status", "pending")
                        .header("Authorization", "Bearer " + token(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.records[0].id").value(assetId));

        String review = "{\"action\":\"approve\",\"note\":\"人工确认合规\"}";
        mvc.perform(post("/api/admin/moderation/assets/" + assetId + "/review")
                        .contentType(APPLICATION_JSON).content(review)
                        .header("Authorization", "Bearer " + token(admin)))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT status FROM moderation_asset WHERE id=?", String.class, assetId))
                .isEqualTo("approved");
        assertThat(jdbc.queryForObject("SELECT reviewed_by FROM moderation_asset WHERE id=?", Long.class, assetId))
                .isEqualTo(admin.getId());

        // 同一资产不能重复放行。
        mvc.perform(post("/api/admin/moderation/assets/" + assetId + "/review")
                        .contentType(APPLICATION_JSON).content(review)
                        .header("Authorization", "Bearer " + token(admin)))
                .andExpect(status().isConflict());

        // 普通用户不能进入审核队列。
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/admin/moderation/assets")
                        .header("Authorization", "Bearer " + token(user)))
                .andExpect(status().isForbidden());
    }

    @Test
    void reportDescriptionIsModerated() {
        User reporter = newUser("USER");
        User seller = newUser("USER");
        Book book = newBook(seller.getId(), "举报对象书");

        ReportRequest req = new ReportRequest();
        req.setTargetType("book");
        req.setTargetId(book.getId());
        req.setReasonCode("other");
        req.setDescription("平台代考，付费包过");
        assertThatThrownBy(() -> reportService.report(reporter.getId(), req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("违规");
    }
}
