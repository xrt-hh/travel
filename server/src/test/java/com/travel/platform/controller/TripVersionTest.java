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
 * 行程版本（P3 模块 B）集成测试。
 * 覆盖：成团自动 v1、保存版本 version_seq 递增、历史列表、并排 diff 字段级标记、
 * 正式成员可保存、非成员 403。
 */
@SpringBootTest
@AutoConfigureMockMvc
class TripVersionTest {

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

    private static final long OWNER_ID = 81001L;
    private static final long USER1 = 81002L; // 正式成员
    private static final long USER2 = 81003L; // 非成员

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
        jdbcTemplate.update("DELETE FROM trip_version WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3B%'))");
        jdbcTemplate.update("DELETE FROM edit_lock WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3B%'))");
        jdbcTemplate.update("DELETE FROM trip_item WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3B%'))");
        jdbcTemplate.update("DELETE FROM trip_day WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3B%'))");
        jdbcTemplate.update("DELETE FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3B%')");
        jdbcTemplate.update("DELETE FROM waitlist WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3B%')");
        jdbcTemplate.update("DELETE FROM member WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3B%')");
        jdbcTemplate.update("DELETE FROM application WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3B%')");
        jdbcTemplate.update("DELETE FROM recruit WHERE title LIKE 'T3B%'");
    }

    private Long insertRecruit() {
        Recruit r = new Recruit();
        r.setOwnerId(OWNER_ID);
        r.setRecruitType("normal");
        r.setTitle("T3B版本测试-" + System.nanoTime());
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

    private Object draft() {
        try {
            return objectMapper.readValue(DRAFT_JSON, Object.class);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void addMember(Long recruitId, Long userId) {
        jdbcTemplate.update("INSERT INTO member (recruit_id, user_id, member_role) VALUES (?, ?, 'member')",
                recruitId, userId);
    }

    private int versionSeq(Long tripId) {
        return jdbcTemplate.queryForObject("SELECT version_seq FROM trip WHERE id = ?", Integer.class, tripId);
    }

    private long versionCount(Long tripId) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM trip_version WHERE trip_id = ?", Long.class, tripId);
    }

    // ==================== 成团自动 v1 ====================

    @Test
    void formTripCreatesV1() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = form(rid);
        assertNotNull(vo);
        assertEquals(1, versionSeq(vo.getId()), "成团后 version_seq 应为 1");
        assertEquals(1L, versionCount(vo.getId()), "成团应自动生成 v1");
        Long curVerId = jdbcTemplate.queryForObject("SELECT current_version_id FROM trip WHERE id = ?", Long.class, vo.getId());
        assertNotNull(curVerId, "current_version_id 应指向 v1");
    }

    // ==================== 保存版本 ====================

    @Test
    void saveVersionIncrements() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = form(rid);
        mockMvc.perform(post("/api/trip/" + vo.getId() + "/version")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"changeSummary\":\"第一次保存\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.versionNo").value(2));
        assertEquals(2, versionSeq(vo.getId()));
        assertEquals(2L, versionCount(vo.getId()));
    }

    @Test
    void saveVersionWithoutSummaryUsesDefault() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = form(rid);
        MvcResult res = mockMvc.perform(post("/api/trip/" + vo.getId() + "/version")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("data");
        assertNotNull(data.get("changeSummary").asText());
    }

    // ==================== diff ====================

    @Test
    void diffMarksModifiedField() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = form(rid);
        long itemId = vo.getDays().get(0).getItems().get(0).getId();
        // 修改备注：门票 -> 门票80
        mockMvc.perform(put("/api/trip/" + vo.getId() + "/item/" + itemId)
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"象鼻山\",\"itemType\":\"spot\",\"remark\":\"门票80\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
        // 保存 v2
        mockMvc.perform(post("/api/trip/" + vo.getId() + "/version")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"changeSummary\":\"改备注\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        MvcResult res = mockMvc.perform(get("/api/trip/" + vo.getId() + "/versions/1/diff")
                        .param("target", "2")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode diff = objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("data");
        assertEquals(1, diff.get("fromVersion").asInt());
        assertEquals(2, diff.get("toVersion").asInt());
        JsonNode day = diff.get("days").get(0);
        assertEquals("modified", day.get("status").asText());
        JsonNode item = day.get("items").get(0);
        assertEquals("象鼻山", item.get("name").asText());
        assertEquals("modified", item.get("status").asText());
        boolean remarkChanged = false;
        for (JsonNode fc : item.get("fieldChanges")) {
            if ("remark".equals(fc.get("field").asText())
                    && "门票".equals(fc.get("from").asText())
                    && "门票80".equals(fc.get("to").asText())) {
                remarkChanged = true;
            }
        }
        assertTrue(remarkChanged, "diff 应标记 remark 字段 门票->门票80 的变化");
    }

    // ==================== 权限 ====================

    @Test
    void memberCanSaveVersion() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = form(rid);
        addMember(rid, USER1);
        mockMvc.perform(post("/api/trip/" + vo.getId() + "/version")
                        .header("Authorization", "Bearer " + u1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"changeSummary\":\"成员保存\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.versionNo").value(2));
    }

    @Test
    void nonMemberSaveVersionForbidden() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = form(rid);
        mockMvc.perform(post("/api/trip/" + vo.getId() + "/version")
                        .header("Authorization", "Bearer " + u2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"changeSummary\":\"越权\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    void listVersionsReadableByMember() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = form(rid);
        addMember(rid, USER1);
        mockMvc.perform(get("/api/trip/" + vo.getId() + "/versions")
                        .header("Authorization", "Bearer " + u1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.length()").value(1));
    }
}
