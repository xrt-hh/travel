package com.travel.platform.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travel.platform.util.JwtUtil;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 招募发布接口集成测试（HTTP 层，含 @Valid 校验 + JWT 拦截器 + 服务层字段校验）。
 * 覆盖 T1.5 验收 V2~V7：普通草稿/直接提交、探索式可见性标记、探索式地名校验、
 * 字段非法拦截、落库回查一致。
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class RecruitCreateTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String auth() {
        return "Bearer " + jwtUtil.generateToken(1L, "user");
    }

    /** V2：普通表单存草稿（submitNow=false）→ status=draft，目的地/草案可见。 */
    @Test
    @Order(1)
    void createNormalDraft() throws Exception {
        String body = """
                {
                  "recruitType": "normal",
                  "title": "南宁青秀山周末游",
                  "description": "周末一起爬山",
                  "destinationId": 1,
                  "budgetMin": 200,
                  "budgetMax": 500,
                  "days": 2,
                  "startDate": "2026-05-01",
                  "endDate": "2026-05-02",
                  "recruitDeadline": "2026-04-25T12:00:00",
                  "quota": 6,
                  "submitNow": false
                }
                """;
        mockMvc.perform(post("/api/recruit").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.ownerId").value(1))
                .andExpect(jsonPath("$.data.recruitType").value("normal"))
                .andExpect(jsonPath("$.data.status").value("draft"))
                .andExpect(jsonPath("$.data.destinationVisible").value(1))
                .andExpect(jsonPath("$.data.draftVisible").value(1))
                .andExpect(jsonPath("$.data.quota").value(6));
    }

    /** V3：普通表单直接提交（submitNow=true）→ status=pending。 */
    @Test
    @Order(2)
    void createNormalSubmit() throws Exception {
        String body = """
                {
                  "recruitType": "normal",
                  "title": "北海银滩三日游",
                  "startDate": "2026-06-10",
                  "endDate": "2026-06-12",
                  "recruitDeadline": "2026-06-01T12:00:00",
                  "quota": 8,
                  "submitNow": true
                }
                """;
        mockMvc.perform(post("/api/recruit").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.status").value("pending"));
    }

    /** V4：探索式创建 → 目的地/草案标记为不可见（0），revealed=0。 */
    @Test
    @Order(3)
    void createExplore() throws Exception {
        String body = """
                {
                  "recruitType": "explore",
                  "title": "神秘之旅等你来",
                  "description": "一个不提前透露目的地的惊喜行程",
                  "destinationId": 2,
                  "draftItinerary": {"day1": "集合出发"},
                  "budgetMin": 500,
                  "budgetMax": 1000,
                  "startDate": "2026-07-01",
                  "endDate": "2026-07-03",
                  "recruitDeadline": "2026-06-20T12:00:00",
                  "quota": 4,
                  "submitNow": false
                }
                """;
        mockMvc.perform(post("/api/recruit").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.recruitType").value("explore"))
                .andExpect(jsonPath("$.data.destinationVisible").value(0))
                .andExpect(jsonPath("$.data.draftVisible").value(0))
                .andExpect(jsonPath("$.data.revealed").value(0))
                .andExpect(jsonPath("$.data.status").value("draft"));
    }

    /** V5：探索式标题含地名（city=南宁）→ 业务码 400。 */
    @Test
    @Order(4)
    void exploreTitleWithPlaceRejected() throws Exception {
        String body = """
                {
                  "recruitType": "explore",
                  "title": "南宁神秘之旅",
                  "startDate": "2026-07-01",
                  "endDate": "2026-07-03",
                  "recruitDeadline": "2026-06-20T12:00:00",
                  "quota": 4
                }
                """;
        mockMvc.perform(post("/api/recruit").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    /** V6：字段非法（结束日期早于出发、预算上限低于下限、名额为 0、递补时限越界）→ 400。 */
    @Test
    @Order(5)
    void invalidFieldsRejected() throws Exception {
        // 结束日期 < 出发日期
        mockMvc.perform(post("/api/recruit").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recruitType":"normal","title":"日期错",
                                 "startDate":"2026-05-10","endDate":"2026-05-01",
                                 "recruitDeadline":"2026-04-20T12:00:00","quota":4}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));

        // 预算上限 < 预算下限
        mockMvc.perform(post("/api/recruit").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recruitType":"normal","title":"预算错",
                                 "budgetMin":800,"budgetMax":500,
                                 "startDate":"2026-05-10","endDate":"2026-05-12",
                                 "recruitDeadline":"2026-04-20T12:00:00","quota":4}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));

        // 名额 0（@Min 拦截）
        mockMvc.perform(post("/api/recruit").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recruitType":"normal","title":"名额错",
                                 "startDate":"2026-05-10","endDate":"2026-05-12",
                                 "recruitDeadline":"2026-04-20T12:00:00","quota":0}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));

        // 递补确认时限 5 小时（<6）
        mockMvc.perform(post("/api/recruit").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recruitType":"normal","title":"递补错",
                                 "backupConfirmHours":5,
                                 "startDate":"2026-05-10","endDate":"2026-05-12",
                                 "recruitDeadline":"2026-04-20T12:00:00","quota":4}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    /** V7：创建后回查库，字段与提交一致。 */
    @Test
    @Order(6)
    void persistConsistent() throws Exception {
        String body = """
                {
                  "recruitType": "normal",
                  "title": "桂林漓江徒步",
                  "budgetMin": 300,
                  "budgetMax": 800,
                  "days": 3,
                  "startDate": "2026-08-01",
                  "endDate": "2026-08-03",
                  "recruitDeadline": "2026-07-20T12:00:00",
                  "quota": 10,
                  "submitNow": false
                }
                """;
        MvcResult result = mockMvc.perform(post("/api/recruit").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();

        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        long id = node.get("data").get("id").asLong();

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT recruit_type, title, quota, budget_min, budget_max, days, status, "
                        + "destination_visible, draft_visible, owner_id FROM recruit WHERE id = ?", id);
        assertEquals("normal", row.get("recruit_type"));
        assertEquals("桂林漓江徒步", row.get("title"));
        assertEquals(10, row.get("quota"));
        assertEquals(300, row.get("budget_min"));
        assertEquals(800, row.get("budget_max"));
        assertEquals(3, row.get("days"));
        assertEquals("draft", row.get("status"));
        assertEquals(1, row.get("destination_visible"));
        assertEquals(1, row.get("draft_visible"));
        // owner_id 为 BIGINT UNSIGNED，JDBC 返回 BigInteger
        assertEquals(1L, ((Number) row.get("owner_id")).longValue());
    }
}
