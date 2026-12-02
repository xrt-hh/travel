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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 报名审批集成测试（HTTP 层）。
 * 覆盖 T2.1/T2.2/T2.4 验收：报名、重复报名、团主报名拦截、审批进正式/候补、拒绝、我的申请、成员列表、权限。
 * 测试数据自造（标题 T2A 前缀隔离），token 由 JwtUtil 生成。
 */
@SpringBootTest
@AutoConfigureMockMvc
class ApplicationTest {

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

    private static final long OWNER_ID = 2L;
    private static final long USER1 = 90011L;
    private static final long USER2 = 90012L;

    private String ownerToken;
    private String u1Token;
    private String u2Token;

    @BeforeEach
    void setup() {
        ownerToken = jwtUtil.generateToken(OWNER_ID, "user");
        u1Token = jwtUtil.generateToken(USER1, "user");
        u2Token = jwtUtil.generateToken(USER2, "user");
        // 清理本测试历史数据（幂等）
        jdbcTemplate.update("DELETE FROM waitlist WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T2A%')");
        jdbcTemplate.update("DELETE FROM member WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T2A%')");
        jdbcTemplate.update("DELETE FROM application WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T2A%')");
        jdbcTemplate.update("DELETE FROM recruit WHERE title LIKE 'T2A%'");
    }

    private Long insertRecruit(String status, int quota) {
        Recruit r = new Recruit();
        r.setOwnerId(OWNER_ID);
        r.setRecruitType("normal");
        r.setTitle("T2A报名测试-" + System.nanoTime());
        r.setDescription("desc");
        r.setCoverUrl("http://cover/a.jpg");
        r.setDestinationId(1L);
        r.setDestinationVisible(1);
        r.setDraftVisible(1);
        r.setBudgetMin(200);
        r.setBudgetMax(500);
        r.setDays(2);
        r.setStartDate(LocalDate.of(2026, 5, 1));
        r.setEndDate(LocalDate.of(2026, 5, 2));
        r.setRecruitDeadline(LocalDateTime.of(2026, 4, 25, 12, 0));
        r.setQuota(quota);
        r.setBackupConfirmHours(24);
        r.setStatus(status);
        r.setRevealed(0);
        r.setViewCount(0);
        recruitMapper.insert(r);
        return r.getId();
    }

    private void apply(Long recruitId, String token) throws Exception {
        mockMvc.perform(post("/api/recruit/" + recruitId + "/apply")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"时间确定，想一起结伴\",\"extraPref\":\"不抽烟\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    private long applicationId(Long recruitId, long userId) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM application WHERE recruit_id = ? AND user_id = ?",
                Long.class, recruitId, userId);
    }

    private void approve(long appId, String token) throws Exception {
        mockMvc.perform(post("/api/application/" + appId + "/approve")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    /** 报名成功：落库 pending。 */
    @Test
    void applySuccess() throws Exception {
        Long rid = insertRecruit("recruiting", 2);
        apply(rid, u1Token);
        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM application WHERE recruit_id = ? AND user_id = ?",
                String.class, rid, USER1);
        assertEquals("pending", status);
    }

    /** 重复报名 → 400。 */
    @Test
    void applyDuplicate() throws Exception {
        Long rid = insertRecruit("recruiting", 2);
        apply(rid, u1Token);
        mockMvc.perform(post("/api/recruit/" + rid + "/apply")
                        .header("Authorization", "Bearer " + u1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"再来一次\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    /** 团主报名自己的招募 → 400。 */
    @Test
    void applyByOwner() throws Exception {
        Long rid = insertRecruit("recruiting", 2);
        mockMvc.perform(post("/api/recruit/" + rid + "/apply")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"我是团主\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    /** 非 recruiting 招募报名 → 400。 */
    @Test
    void applyNotRecruiting() throws Exception {
        Long rid = insertRecruit("pending", 2);
        mockMvc.perform(post("/api/recruit/" + rid + "/apply")
                        .header("Authorization", "Bearer " + u1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"想报名\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    /** 审批通过：正式成员未满 → member。 */
    @Test
    void approveToMember() throws Exception {
        Long rid = insertRecruit("recruiting", 2);
        apply(rid, u1Token);
        approve(applicationId(rid, USER1), ownerToken);
        String role = jdbcTemplate.queryForObject(
                "SELECT member_role FROM member WHERE recruit_id = ? AND user_id = ?",
                String.class, rid, USER1);
        assertEquals("member", role);
        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM application WHERE recruit_id = ? AND user_id = ?",
                String.class, rid, USER1);
        assertEquals("approved", status);
    }

    /** 审批通过：名额已满 → 进候补（member_role=backup + waitlist 队列）。 */
    @Test
    void approveWhenFullToBackup() throws Exception {
        Long rid = insertRecruit("recruiting", 1);
        apply(rid, u1Token);
        apply(rid, u2Token);
        // 先批 user1 进正式成员（quota=1 满）
        approve(applicationId(rid, USER1), ownerToken);
        // 再批 user2 → 名额满 → 候补
        approve(applicationId(rid, USER2), ownerToken);
        String role = jdbcTemplate.queryForObject(
                "SELECT member_role FROM member WHERE recruit_id = ? AND user_id = ?",
                String.class, rid, USER2);
        assertEquals("backup", role);
        Integer queueNo = jdbcTemplate.queryForObject(
                "SELECT queue_no FROM waitlist WHERE recruit_id = ? AND user_id = ?",
                Integer.class, rid, USER2);
        assertEquals(Integer.valueOf(1), queueNo);
    }

    /** 审批拒绝：附理由。 */
    @Test
    void reject() throws Exception {
        Long rid = insertRecruit("recruiting", 2);
        apply(rid, u1Token);
        long appId = applicationId(rid, USER1);
        mockMvc.perform(post("/api/application/" + appId + "/reject")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"时间不合适\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
        String row = jdbcTemplate.queryForObject(
                "SELECT status, reject_reason FROM application WHERE id = ?",
                (rs, i) -> rs.getString("status") + "|" + rs.getString("reject_reason"), appId);
        assertEquals("rejected|时间不合适", row);
    }

    /** 非团主审批 → 403。 */
    @Test
    void approveByNonOwner() throws Exception {
        Long rid = insertRecruit("recruiting", 2);
        apply(rid, u1Token);
        long appId = applicationId(rid, USER1);
        // user2 不是团主，尝试审批 → 403
        mockMvc.perform(post("/api/application/" + appId + "/approve")
                        .header("Authorization", "Bearer " + u2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(403));
    }

    /** 我的申请列表：包含报名记录与招募标题。 */
    @Test
    void myApplications() throws Exception {
        Long rid = insertRecruit("recruiting", 2);
        apply(rid, u1Token);
        MvcResult res = mockMvc.perform(get("/api/application/mine")
                        .header("Authorization", "Bearer " + u1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode records = objectMapper.readTree(res.getResponse().getContentAsByteArray())
                .get("data").get("records");
        assertTrue(records.size() >= 1, "我的申请应包含报名记录");
        boolean found = false;
        for (JsonNode r : records) {
            if (r.get("recruitId").asLong() == rid) {
                found = true;
                assertNotNull(r.get("recruitTitle"));
                break;
            }
        }
        assertTrue(found, "应找到报名记录");
    }

    /** 成员列表：含正式成员与候补名次。 */
    @Test
    void membersList() throws Exception {
        Long rid = insertRecruit("recruiting", 1);
        apply(rid, u1Token);
        apply(rid, u2Token);
        approve(applicationId(rid, USER1), ownerToken);
        approve(applicationId(rid, USER2), ownerToken);
        MvcResult res = mockMvc.perform(get("/api/recruit/" + rid + "/members")
                        .header("Authorization", "Bearer " + u1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode arr = objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("data");
        assertEquals(2, arr.size(), "团主未入成员，应为 2 名报名成员");
    }

    /** 游客报名 → 401。 */
    @Test
    void guestCannotApply() throws Exception {
        Long rid = insertRecruit("recruiting", 2);
        mockMvc.perform(post("/api/recruit/" + rid + "/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"想报名\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401));
    }
}
