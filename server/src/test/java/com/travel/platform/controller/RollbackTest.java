package com.travel.platform.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travel.platform.entity.Recruit;
import com.travel.platform.mapper.RecruitMapper;
import com.travel.platform.service.TripService;
import com.travel.platform.util.JwtUtil;
import com.travel.platform.vo.TripVO;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 回滚申请（P3 模块 D · T3.8）集成测试。
 * 覆盖：申请→团主批准后版本链 +1 且 rollback_from 正确、历史一条不少、
 * 回滚后 diff 可见、驳回不生成版本、过期拒绝、非团主批准 403、成员可读列表。
 */
@SpringBootTest
@AutoConfigureMockMvc
class RollbackTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private RecruitMapper recruitMapper;
    @Autowired
    private TripService tripService;
    @Autowired
    private JwtUtil jwtUtil;

    private static final long OWNER_ID = 82001L;
    private static final long USER1 = 82002L; // 正式成员
    private static final long USER2 = 82003L; // 非成员

    private String ownerToken;
    private String u1Token;
    private String u2Token;

    private static final String DRAFT_JSON = "{\"days\":["
            + "{\"dayIndex\":1,\"title\":\"Day1 桂林\",\"items\":[{\"name\":\"象鼻山\",\"itemType\":\"spot\",\"remark\":\"门票\"}]}"
            + "]}";

    @BeforeEach
    void setup() {
        ownerToken = jwtUtil.generateToken(OWNER_ID, "user");
        u1Token = jwtUtil.generateToken(USER1, "user");
        u2Token = jwtUtil.generateToken(USER2, "user");
        jdbcTemplate.update("DELETE FROM rollback_request WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DR%'))");
        jdbcTemplate.update("DELETE FROM vote_ballot WHERE vote_id IN (SELECT id FROM vote WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DR%')))");
        jdbcTemplate.update("DELETE FROM vote_option WHERE vote_id IN (SELECT id FROM vote WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DR%')))");
        jdbcTemplate.update("DELETE FROM vote WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DR%'))");
        jdbcTemplate.update("DELETE FROM trip_version WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DR%'))");
        jdbcTemplate.update("DELETE FROM edit_lock WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DR%'))");
        jdbcTemplate.update("DELETE FROM trip_item WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DR%'))");
        jdbcTemplate.update("DELETE FROM trip_day WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DR%'))");
        jdbcTemplate.update("DELETE FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DR%')");
        jdbcTemplate.update("DELETE FROM waitlist WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DR%')");
        jdbcTemplate.update("DELETE FROM member WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DR%')");
        jdbcTemplate.update("DELETE FROM application WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DR%')");
        jdbcTemplate.update("DELETE FROM recruit WHERE title LIKE 'T3DR%'");
    }

    // ==================== 辅助 ====================

    private Long insertRecruit() {
        Recruit r = new Recruit();
        r.setOwnerId(OWNER_ID);
        r.setRecruitType("normal");
        r.setTitle("T3DR回滚测试-" + System.nanoTime());
        r.setDescription("desc");
        r.setCoverUrl("http://cover/a.jpg");
        r.setDestinationId(1L);
        r.setDestinationVisible(1);
        r.setDraftVisible(1);
        r.setBudgetMin(200);
        r.setBudgetMax(500);
        r.setDays(1);
        r.setDraftItinerary(draft());
        r.setStartDate(LocalDate.now().plusDays(5));
        r.setEndDate(LocalDate.now().plusDays(6));
        r.setRecruitDeadline(LocalDateTime.now().minusHours(1));
        r.setQuota(3);
        r.setBackupConfirmHours(24);
        r.setStatus("waiting");
        r.setRevealed(0);
        r.setViewCount(0);
        recruitMapper.insert(r);
        return r.getId();
    }

    private TripVO form(Long recruitId) {
        return tripService.formTrip(recruitId);
    }

    private void addMember(Long recruitId, Long userId) {
        jdbcTemplate.update("INSERT INTO member (recruit_id, user_id, member_role) VALUES (?, ?, 'member')",
                recruitId, userId);
    }

    private Object draft() {
        try {
            return objectMapper.readValue(DRAFT_JSON, Object.class);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private long versionId(Long tripId, int versionNo) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM trip_version WHERE trip_id = ? AND version_no = ?", Long.class, tripId, versionNo);
    }

    private long versionCount(Long tripId) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM trip_version WHERE trip_id = ?", Long.class, tripId);
    }

    private int versionSeq(Long tripId) {
        return jdbcTemplate.queryForObject("SELECT version_seq FROM trip WHERE id = ?", Integer.class, tripId);
    }

    private Integer rollbackFrom(Long tripId, int versionNo) {
        return jdbcTemplate.queryForObject(
                "SELECT rollback_from FROM trip_version WHERE trip_id = ? AND version_no = ?", Integer.class, tripId, versionNo);
    }

    private String itemName(Long tripId) {
        return jdbcTemplate.queryForObject("SELECT name FROM trip_item WHERE trip_id = ? LIMIT 1", String.class, tripId);
    }

    /** 建一个「v1 → 改名并保存 v2」的行程，返回 tripId。 */
    private TripVO prepareTwoVersions() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = form(rid);
        long itemId = vo.getDays().get(0).getItems().get(0).getId();
        mockMvc.perform(put("/api/trip/" + vo.getId() + "/item/" + itemId)
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"漓江\",\"itemType\":\"spot\",\"remark\":\"门票\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
        mockMvc.perform(post("/api/trip/" + vo.getId() + "/version")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"changeSummary\":\"改名\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
        assertEquals(2, versionSeq(vo.getId()));
        return vo;
    }

    // ==================== 用例 ====================

    @Test
    void approveRollsBackAndAppendsVersion() throws Exception {
        TripVO vo = prepareTwoVersions();
        long v1 = versionId(vo.getId(), 1);
        // 提交回滚申请（团主本人）
        MvcResult res = mockMvc.perform(post("/api/trip/" + vo.getId() + "/version/" + v1 + "/rollback-request")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"改错了想回到初始\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        long requestId = objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("data").get("id").asLong();

        // 团主批准 → 执行回滚
        mockMvc.perform(post("/api/rollback/" + requestId + "/approve")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.status").value("approved"));

        // 版本链：v3 由回滚生成，rollback_from=1，历史一条不少
        assertEquals(3, versionSeq(vo.getId()));
        assertEquals(3L, versionCount(vo.getId()));
        assertEquals(1, rollbackFrom(vo.getId(), 3));
        // 行程内容恢复到 v1
        assertEquals("象鼻山", itemName(vo.getId()));
    }

    @Test
    void rollbackKeepsHistoryAndDiffVisible() throws Exception {
        TripVO vo = prepareTwoVersions();
        long v1 = versionId(vo.getId(), 1);
        MvcResult res = mockMvc.perform(post("/api/trip/" + vo.getId() + "/version/" + v1 + "/rollback-request")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"回滚\"}"))
                .andExpect(status().isOk())
                .andReturn();
        long requestId = objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("data").get("id").asLong();
        mockMvc.perform(post("/api/rollback/" + requestId + "/approve")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk());

        // 历史列表 3 条
        mockMvc.perform(get("/api/trip/" + vo.getId() + "/versions")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3));
        // v3 → v2 diff：应标记 name 漓江 -> 象鼻山
        MvcResult diff = mockMvc.perform(get("/api/trip/" + vo.getId() + "/versions/2/diff")
                        .param("target", "3")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode d = objectMapper.readTree(diff.getResponse().getContentAsByteArray()).get("data");
        // 改名被 diff 引擎（name 为对齐键）视为 漓江 removed + 象鼻山 added
        boolean hasRemoved = false;
        boolean hasAdded = false;
        for (JsonNode it : d.get("days").get(0).get("items")) {
            if ("漓江".equals(it.get("name").asText()) && "removed".equals(it.get("status").asText())) {
                hasRemoved = true;
            }
            if ("象鼻山".equals(it.get("name").asText()) && "added".equals(it.get("status").asText())) {
                hasAdded = true;
            }
        }
        assertTrue(hasRemoved, "diff 应标记漓江 removed");
        assertTrue(hasAdded, "diff 应标记象鼻山 added");
    }

    @Test
    void rejectDoesNotRollback() throws Exception {
        TripVO vo = prepareTwoVersions();
        long v1 = versionId(vo.getId(), 1);
        MvcResult res = mockMvc.perform(post("/api/trip/" + vo.getId() + "/version/" + v1 + "/rollback-request")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"回滚\"}"))
                .andExpect(status().isOk())
                .andReturn();
        long requestId = objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("data").get("id").asLong();

        mockMvc.perform(post("/api/rollback/" + requestId + "/reject")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rejectReason\":\"暂不回滚\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 版本数不变，内容不变
        assertEquals(2, versionSeq(vo.getId()));
        assertEquals(2L, versionCount(vo.getId()));
        assertEquals("漓江", itemName(vo.getId()));
    }

    @Test
    void expiredRequestCannotApprove() throws Exception {
        TripVO vo = prepareTwoVersions();
        long v1 = versionId(vo.getId(), 1);
        MvcResult res = mockMvc.perform(post("/api/trip/" + vo.getId() + "/version/" + v1 + "/rollback-request")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"回滚\"}"))
                .andExpect(status().isOk())
                .andReturn();
        long requestId = objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("data").get("id").asLong();
        // 模拟过期
        jdbcTemplate.update("UPDATE rollback_request SET expire_at = ? WHERE id = ?",
                LocalDateTime.now().minusMinutes(1), requestId);

        mockMvc.perform(post("/api/rollback/" + requestId + "/approve")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));

        assertEquals(2, versionSeq(vo.getId()));
    }

    @Test
    void nonOwnerApproveForbidden() throws Exception {
        TripVO vo = prepareTwoVersions();
        long v1 = versionId(vo.getId(), 1);
        addMember(vo.getRecruitId(), USER1);
        MvcResult res = mockMvc.perform(post("/api/trip/" + vo.getId() + "/version/" + v1 + "/rollback-request")
                        .header("Authorization", "Bearer " + u1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"成员申请回滚\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        long requestId = objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("data").get("id").asLong();

        // 成员（非团主）批准 → 403
        mockMvc.perform(post("/api/rollback/" + requestId + "/approve")
                        .header("Authorization", "Bearer " + u1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(403));
        assertEquals(2, versionSeq(vo.getId()));
    }

    @Test
    void listReadableByMember() throws Exception {
        TripVO vo = prepareTwoVersions();
        addMember(vo.getRecruitId(), USER1);
        long v1 = versionId(vo.getId(), 1);
        mockMvc.perform(post("/api/trip/" + vo.getId() + "/version/" + v1 + "/rollback-request")
                        .header("Authorization", "Bearer " + u1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"回滚\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/trip/" + vo.getId() + "/rollback-requests")
                        .header("Authorization", "Bearer " + u1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].status").value("pending"))
                .andExpect(jsonPath("$.data[0].versionNo").value(1));
    }

    @Test
    void submitWrongVersionRejected() throws Exception {
        TripVO vo = prepareTwoVersions();
        mockMvc.perform(post("/api/trip/" + vo.getId() + "/version/999999/rollback-request")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"不存在的版本\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void rollbackRequestHasExpireAt() throws Exception {
        TripVO vo = prepareTwoVersions();
        long v1 = versionId(vo.getId(), 1);
        MvcResult res = mockMvc.perform(post("/api/trip/" + vo.getId() + "/version/" + v1 + "/rollback-request")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"回滚\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("data");
        assertNotNull(data.get("expireAt").asText());
        assertTrue(data.get("decidedBy").isNull(), "未处理时 decidedBy 应为 null");
    }
}
