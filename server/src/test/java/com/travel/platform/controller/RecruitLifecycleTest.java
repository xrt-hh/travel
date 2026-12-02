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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 招募生命周期集成测试（HTTP 层）：提交审核 / 取消招募 / 删除草稿。
 * 覆盖 T1.7 验收 V2~V5：状态机流转、owner 权限 403、截止时间校验、逻辑删除。
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class RecruitLifecycleTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String auth() {
        return auth(1L);
    }

    private String auth(Long userId) {
        return "Bearer " + jwtUtil.generateToken(userId, "user");
    }

    /** 创建招募并返回 id。 */
    private long createRecruit(String body) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/recruit").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("data").get("id").asLong();
    }

    /** 未过期草稿（deadline 在未来，且早于出发日期）。 */
    private String draftBody() {
        return """
                {
                  "recruitType": "normal",
                  "title": "生命周期测试草稿",
                  "startDate": "2027-06-10",
                  "endDate": "2027-06-12",
                  "recruitDeadline": "2027-06-01T12:00:00",
                  "quota": 6,
                  "submitNow": false
                }
                """;
    }

    /** V2：submit 草稿 → pending，落库一致。 */
    @Test
    @Order(1)
    void submitDraftToPending() throws Exception {
        long id = createRecruit(draftBody());
        mockMvc.perform(post("/api/recruit/" + id + "/submit").header("Authorization", auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.status").value("pending"));

        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM recruit WHERE id = ?", String.class, id);
        assertEquals("pending", status);
    }

    /** V2：非 draft 态 submit 报错（对 pending 再提交）。 */
    @Test
    @Order(2)
    void submitNonDraftRejected() throws Exception {
        long id = createRecruit("""
                {
                  "recruitType": "normal",
                  "title": "直接提交的招募",
                  "startDate": "2027-07-10",
                  "endDate": "2027-07-12",
                  "recruitDeadline": "2027-07-01T12:00:00",
                  "quota": 6,
                  "submitNow": true
                }
                """);
        mockMvc.perform(post("/api/recruit/" + id + "/submit").header("Authorization", auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    /** V2：截止时间已过的草稿 submit 报错。 */
    @Test
    @Order(3)
    void submitExpiredDeadlineRejected() throws Exception {
        long id = createRecruit("""
                {
                  "recruitType": "normal",
                  "title": "已过截止时间的草稿",
                  "startDate": "2026-06-10",
                  "endDate": "2026-06-12",
                  "recruitDeadline": "2026-06-01T12:00:00",
                  "quota": 6,
                  "submitNow": false
                }
                """);
        mockMvc.perform(post("/api/recruit/" + id + "/submit").header("Authorization", auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    /** V3：pending → cancelled，记录保留（deleted=0）。 */
    @Test
    @Order(4)
    void cancelPendingToCancelled() throws Exception {
        long id = createRecruit(draftBody());
        mockMvc.perform(post("/api/recruit/" + id + "/submit").header("Authorization", auth()))
                .andExpect(jsonPath("$.code").value(200));
        mockMvc.perform(post("/api/recruit/" + id + "/cancel").header("Authorization", auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.status").value("cancelled"));

        Integer deleted = jdbcTemplate.queryForObject(
                "SELECT deleted FROM recruit WHERE id = ?", Integer.class, id);
        assertEquals(0, deleted.intValue());
    }

    /** V3：draft 态 cancel 报错。 */
    @Test
    @Order(5)
    void cancelDraftRejected() throws Exception {
        long id = createRecruit(draftBody());
        mockMvc.perform(post("/api/recruit/" + id + "/cancel").header("Authorization", auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    /** V4：draft → 逻辑删除（deleted=1），记录仍在但对外不可见。 */
    @Test
    @Order(6)
    void deleteDraftSoftDelete() throws Exception {
        long id = createRecruit(draftBody());
        mockMvc.perform(delete("/api/recruit/" + id).header("Authorization", auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        Integer deleted = jdbcTemplate.queryForObject(
                "SELECT deleted FROM recruit WHERE id = ?", Integer.class, id);
        assertEquals(1, deleted.intValue());
    }

    /** V4：非 draft 态 delete 报错。 */
    @Test
    @Order(7)
    void deleteNonDraftRejected() throws Exception {
        long id = createRecruit("""
                {
                  "recruitType": "normal",
                  "title": "待审核不可删",
                  "startDate": "2027-08-10",
                  "endDate": "2027-08-12",
                  "recruitDeadline": "2027-08-01T12:00:00",
                  "quota": 6,
                  "submitNow": true
                }
                """);
        mockMvc.perform(delete("/api/recruit/" + id).header("Authorization", auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    /** V5：非团主操作他人招募 → 403。 */
    @Test
    @Order(8)
    void notOwnerForbidden() throws Exception {
        long id = createRecruit(draftBody());
        mockMvc.perform(post("/api/recruit/" + id + "/submit").header("Authorization", auth(2L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(403));
        mockMvc.perform(post("/api/recruit/" + id + "/cancel").header("Authorization", auth(2L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(403));
        mockMvc.perform(delete("/api/recruit/" + id).header("Authorization", auth(2L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(403));
    }
}
