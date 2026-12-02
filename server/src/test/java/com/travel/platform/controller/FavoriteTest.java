package com.travel.platform.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travel.platform.entity.Recruit;
import com.travel.platform.mapper.RecruitMapper;
import com.travel.platform.util.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 收藏功能集成测试（HTTP 层）。
 * 覆盖 T1.9 验收：收藏/取消/幂等/列表/探索式脱敏/游客无权。
 * 测试数据自造（标题 T19F 前缀隔离），token 直接由 JwtUtil 生成（不依赖 seed 用户）。
 */
@SpringBootTest
@AutoConfigureMockMvc
class FavoriteTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private RecruitMapper recruitMapper;

    @Autowired
    private JwtUtil jwtUtil;

    private static final long USER_ID = 90001L;
    private String token;

    @BeforeEach
    void setup() {
        token = jwtUtil.generateToken(USER_ID, "user");
        // 清理本测试历史数据（幂等）
        jdbcTemplate.update("DELETE FROM favorite WHERE user_id = ?", USER_ID);
        jdbcTemplate.update("DELETE FROM recruit WHERE title LIKE 'T19F%'");
    }

    private Long insertRecruit(String type, int revealed, String cover) {
        Recruit r = new Recruit();
        r.setOwnerId(2L);
        r.setRecruitType(type);
        r.setTitle("T19F收藏测试-" + System.nanoTime());
        r.setDescription("desc");
        r.setCoverUrl(cover);
        r.setDestinationId(1L);
        r.setDestinationVisible("explore".equals(type) ? 0 : 1);
        r.setDraftVisible("explore".equals(type) ? 0 : 1);
        r.setBudgetMin(200);
        r.setBudgetMax(500);
        r.setDays(2);
        r.setStartDate(LocalDate.of(2026, 5, 1));
        r.setEndDate(LocalDate.of(2026, 5, 2));
        r.setRecruitDeadline(LocalDateTime.of(2026, 4, 25, 12, 0));
        r.setQuota(6);
        r.setBackupConfirmHours(24);
        r.setStatus("recruiting");
        r.setRevealed(revealed);
        r.setViewCount(0);
        recruitMapper.insert(r);
        return r.getId();
    }

    /** 收藏成功 + 重复收藏幂等（唯一约束兜底）。 */
    @Test
    void favoriteAndIdempotent() throws Exception {
        Long id = insertRecruit("normal", 0, "http://cover/fav.jpg");
        mockMvc.perform(post("/api/recruit/" + id + "/favorite")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
        // 重复收藏：幂等，不报错
        mockMvc.perform(post("/api/recruit/" + id + "/favorite")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
        Integer cnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM favorite WHERE user_id = ? AND recruit_id = ?",
                Integer.class, USER_ID, id);
        assertEquals(Integer.valueOf(1), cnt);
    }

    /** 详情回填 favorited：登录态返回 true。 */
    @Test
    void detailFavoritedFlag() throws Exception {
        Long id = insertRecruit("normal", 0, "http://cover/fav.jpg");
        mockMvc.perform(post("/api/recruit/" + id + "/favorite")
                .header("Authorization", "Bearer " + token));
        mockMvc.perform(get("/api/recruit/" + id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.favorited").value(true));
    }

    /** 取消收藏后详情 favorited 为 false。 */
    @Test
    void unfavorite() throws Exception {
        Long id = insertRecruit("normal", 0, "http://cover/fav.jpg");
        mockMvc.perform(post("/api/recruit/" + id + "/favorite")
                .header("Authorization", "Bearer " + token));
        mockMvc.perform(delete("/api/recruit/" + id + "/favorite")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
        Integer cnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM favorite WHERE user_id = ? AND recruit_id = ?",
                Integer.class, USER_ID, id);
        assertEquals(Integer.valueOf(0), cnt);
    }

    /** 收藏列表：包含已收藏招募。 */
    @Test
    void favoritesList() throws Exception {
        Long id = insertRecruit("normal", 0, "http://cover/fav.jpg");
        mockMvc.perform(post("/api/recruit/" + id + "/favorite")
                .header("Authorization", "Bearer " + token));
        MvcResult res = mockMvc.perform(get("/api/recruit/favorites")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode records = objectMapper.readTree(res.getResponse().getContentAsByteArray())
                .get("data").get("records");
        boolean found = false;
        for (JsonNode r : records) {
            if (r.get("id").asLong() == id) {
                found = true;
                break;
            }
        }
        assertTrue(found, "收藏列表应包含已收藏招募");
    }

    /** 探索式未揭晓的收藏项仍脱敏（destinationId/coverUrl 为 null）。 */
    @Test
    void exploreFavoritedDesensitized() throws Exception {
        Long id = insertRecruit("explore", 0, "http://cover/secret.jpg");
        mockMvc.perform(post("/api/recruit/" + id + "/favorite")
                .header("Authorization", "Bearer " + token));
        MvcResult res = mockMvc.perform(get("/api/recruit/favorites")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode records = objectMapper.readTree(res.getResponse().getContentAsByteArray())
                .get("data").get("records");
        JsonNode target = null;
        for (JsonNode r : records) {
            if (r.get("id").asLong() == id) {
                target = r;
                break;
            }
        }
        assertTrue(target != null, "应能找到收藏的探索式招募");
        assertTrue(target.get("destinationId").isNull(), "探索式未揭晓 destinationId 应脱敏");
        assertTrue(target.get("coverUrl").isNull(), "探索式未揭晓 coverUrl 应脱敏");
    }

    /** 游客无权收藏（无 token → 401）。 */
    @Test
    void guestCannotFavorite() throws Exception {
        Long id = insertRecruit("normal", 0, "http://cover/fav.jpg");
        mockMvc.perform(post("/api/recruit/" + id + "/favorite"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401));
    }

    /** 游客无权查看收藏列表（无 token → 401）。 */
    @Test
    void guestCannotListFavorites() throws Exception {
        mockMvc.perform(get("/api/recruit/favorites"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401));
    }

    /** 收藏不存在的招募 → 404。 */
    @Test
    void favoriteNotFound() throws Exception {
        mockMvc.perform(post("/api/recruit/99999999/favorite")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(404));
    }
}
