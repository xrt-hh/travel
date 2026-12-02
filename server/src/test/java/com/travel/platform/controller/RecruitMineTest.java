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
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 「我发布的」接口集成测试（HTTP 层）。
 * 覆盖 T1.12 验收：仅本人、多状态齐全、时间倒序、探索式不脱敏、驳回理由回填、分页、游客 401。
 * 测试数据自造（标题 T1M 前缀隔离），token 由 JwtUtil 直接生成。
 */
@SpringBootTest
@AutoConfigureMockMvc
class RecruitMineTest {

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

    private static final long OWNER_ID = 91001L;
    private static final long OTHER_ID = 91002L;

    private String ownerToken;
    private Long m1, m2, m3, m4, m5, other;

    @BeforeEach
    void setup() {
        ownerToken = jwtUtil.generateToken(OWNER_ID, "user");
        // 清理本测试历史数据（幂等）
        jdbcTemplate.update("DELETE FROM recruit WHERE title LIKE 'T1M%'");

        // owner 的 5 条：不同状态，createdAt 递增（时间倒序期望 m5→m1）
        m1 = insertRecruit(OWNER_ID, "normal", "draft", 1, "http://c/1.jpg", 1L,
                "标题含敏感词", LocalDateTime.of(2026, 1, 1, 0, 0));
        m2 = insertRecruit(OWNER_ID, "normal", "pending", 1, "http://c/2.jpg", 1L,
                null, LocalDateTime.of(2026, 1, 2, 0, 0));
        m3 = insertRecruit(OWNER_ID, "normal", "recruiting", 1, "http://c/3.jpg", 1L,
                null, LocalDateTime.of(2026, 1, 3, 0, 0));
        // 探索式未揭晓：destinationId=2、coverUrl 非空，用于验证「不脱敏」
        m4 = insertRecruit(OWNER_ID, "explore", "recruiting", 0, "http://c/secret.jpg", 2L,
                null, LocalDateTime.of(2026, 1, 4, 0, 0));
        m5 = insertRecruit(OWNER_ID, "normal", "cancelled", 1, "http://c/5.jpg", 1L,
                null, LocalDateTime.of(2026, 1, 5, 0, 0));

        // 他人 1 条（不应出现在 mine）
        other = insertRecruit(OTHER_ID, "normal", "recruiting", 1, "http://c/o.jpg", 1L,
                null, LocalDateTime.of(2026, 1, 6, 0, 0));
    }

    private Long insertRecruit(long ownerId, String type, String status, int revealed, String cover,
                               Long destId, String rejectReason, LocalDateTime createdAt) {
        Recruit r = new Recruit();
        r.setOwnerId(ownerId);
        r.setRecruitType(type);
        r.setTitle("T1M我的发布-" + System.nanoTime());
        r.setDescription("desc");
        r.setCoverUrl(cover);
        r.setDestinationId(destId);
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
        r.setStatus(status);
        r.setRevealed(revealed);
        r.setRejectReason(rejectReason);
        r.setViewCount(0);
        r.setCreatedAt(createdAt);
        recruitMapper.insert(r);
        return r.getId();
    }

    /** 请求 mine 接口，返回 records 中的 id 列表（按返回顺序）。 */
    private List<Long> fetchIds(String token, String pageNum, String pageSize) throws Exception {
        var builder = get("/api/recruit/mine");
        if (token != null) {
            builder = builder.header("Authorization", "Bearer " + token);
        }
        if (pageNum != null) {
            builder = builder.param("pageNum", pageNum);
        }
        if (pageSize != null) {
            builder = builder.param("pageSize", pageSize);
        }
        MvcResult res = mockMvc.perform(builder)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode records = objectMapper.readTree(res.getResponse().getContentAsByteArray())
                .get("data").get("records");
        List<Long> ids = new ArrayList<>();
        for (JsonNode r : records) {
            ids.add(r.get("id").asLong());
        }
        return ids;
    }

    /** 仅返回本人招募 + 所有状态齐全 + 时间倒序。 */
    @Test
    void mineReturnsOwnSorted() throws Exception {
        List<Long> ids = fetchIds(ownerToken, null, null);
        assertEquals(List.of(m5, m4, m3, m2, m1), ids, "应按 createdAt 倒序且只含本人");
        assertFalse(ids.contains(other), "不应包含他人招募");
    }

    /** 探索式未揭晓：团主看自己的招募不脱敏（destinationId/coverUrl 可见）。 */
    @Test
    void mineExploreNotDesensitized() throws Exception {
        MvcResult res = mockMvc.perform(get("/api/recruit/mine")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode records = objectMapper.readTree(res.getResponse().getContentAsByteArray())
                .get("data").get("records");
        JsonNode target = null;
        for (JsonNode r : records) {
            if (r.get("id").asLong() == m4) {
                target = r;
                break;
            }
        }
        assertTrue(target != null, "应找到探索式招募");
        assertEquals("explore", target.get("recruitType").asText());
        assertEquals(2L, target.get("destinationId").asLong(), "团主应能看到自己的探索式目的地");
        assertEquals("http://c/secret.jpg", target.get("coverUrl").asText(), "团主应能看到自己的探索式封面");
    }

    /** 驳回理由回填：被驳回的草稿在「我发布的」里可见 rejectReason。 */
    @Test
    void mineRejectReason() throws Exception {
        MvcResult res = mockMvc.perform(get("/api/recruit/mine")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode records = objectMapper.readTree(res.getResponse().getContentAsByteArray())
                .get("data").get("records");
        JsonNode target = null;
        for (JsonNode r : records) {
            if (r.get("id").asLong() == m1) {
                target = r;
                break;
            }
        }
        assertTrue(target != null, "应找到草稿招募");
        assertEquals("标题含敏感词", target.get("rejectReason").asText(), "驳回理由应回填");
    }

    /** 分页：pageSize=2 返回 2 条、total=5。 */
    @Test
    void minePagination() throws Exception {
        MvcResult res = mockMvc.perform(get("/api/recruit/mine")
                        .header("Authorization", "Bearer " + ownerToken)
                        .param("pageNum", "1")
                        .param("pageSize", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("data");
        assertEquals(5, data.get("total").asLong(), "本人共 5 条");
        assertEquals(2, data.get("records").size(), "pageSize=2 应返回 2 条");
    }

    /** 游客无权查看「我发布的」（无 token → 401）。 */
    @Test
    void guestCannotMine() throws Exception {
        mockMvc.perform(get("/api/recruit/mine"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401));
    }
}
