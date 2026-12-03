package com.travel.platform.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travel.platform.entity.Recruit;
import com.travel.platform.mapper.RecruitMapper;
import com.travel.platform.service.TripService;
import com.travel.platform.task.TripFormedTask;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 行程共建（P3 模块 A）集成测试。
 * 覆盖：成团流转（满员→waiting、截止到→formed+行程）、草案/无草案初始化、
 * 天 CRUD（至少保留 1 天）、地点项 CRUD、排序、权限。
 * 测试数据自造（标题 T3A 前缀隔离），token 由 JwtUtil 生成。
 */
@SpringBootTest
@AutoConfigureMockMvc
class TripTest {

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
    private TripFormedTask tripFormedTask;

    @Autowired
    private JwtUtil jwtUtil;

    private static final long OWNER_ID = 80001L;
    private static final long USER1 = 80002L;
    private static final long USER2 = 80003L;

    private String ownerToken;
    private String u1Token;
    private String u2Token;

    private static final String DRAFT_JSON = "{\"days\":["
            + "{\"dayIndex\":1,\"title\":\"Day1 桂林市区\",\"items\":[{\"name\":\"象鼻山\",\"itemType\":\"spot\",\"remark\":\"门票75\"},{\"name\":\"两江四湖\",\"itemType\":\"spot\"}]},"
            + "{\"dayIndex\":2,\"title\":\"Day2 阳朔\",\"items\":[{\"name\":\"遇龙河\",\"itemType\":\"spot\"}]}"
            + "]}";

    @BeforeEach
    void setup() {
        ownerToken = jwtUtil.generateToken(OWNER_ID, "user");
        u1Token = jwtUtil.generateToken(USER1, "user");
        u2Token = jwtUtil.generateToken(USER2, "user");
        // 清理本测试历史数据（幂等）
        jdbcTemplate.update("DELETE FROM trip_version WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3A%'))");
        jdbcTemplate.update("DELETE FROM edit_lock WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3A%'))");
        jdbcTemplate.update("DELETE FROM trip_item WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3A%'))");
        jdbcTemplate.update("DELETE FROM trip_day WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3A%'))");
        jdbcTemplate.update("DELETE FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3A%')");
        jdbcTemplate.update("DELETE FROM waitlist WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3A%')");
        jdbcTemplate.update("DELETE FROM member WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3A%')");
        jdbcTemplate.update("DELETE FROM application WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3A%')");
        jdbcTemplate.update("DELETE FROM recruit WHERE title LIKE 'T3A%'");
    }

    private Long insertRecruit(String status, int quota, Object draftItinerary, LocalDateTime deadline) {
        Recruit r = new Recruit();
        r.setOwnerId(OWNER_ID);
        r.setRecruitType("normal");
        r.setTitle("T3A行程测试-" + System.nanoTime());
        r.setDescription("desc");
        r.setCoverUrl("http://cover/a.jpg");
        r.setDestinationId(1L);
        r.setDestinationVisible(1);
        r.setDraftVisible(1);
        r.setBudgetMin(200);
        r.setBudgetMax(500);
        r.setDays(3);
        r.setStartDate(LocalDate.now().plusDays(5));
        r.setEndDate(LocalDate.now().plusDays(7));
        r.setRecruitDeadline(deadline);
        r.setQuota(quota);
        r.setBackupConfirmHours(24);
        r.setStatus(status);
        r.setRevealed(0);
        r.setViewCount(0);
        r.setDraftItinerary(draftItinerary);
        recruitMapper.insert(r);
        return r.getId();
    }

    private void apply(Long recruitId, String token) throws Exception {
        mockMvc.perform(post("/api/recruit/" + recruitId + "/apply")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"时间确定，想一起结伴\"}"))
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

    private String recruitStatus(Long recruitId) {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM recruit WHERE id = ?", String.class, recruitId);
    }

    private Long tripCount(Long recruitId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM trip WHERE recruit_id = ?", Long.class, recruitId);
    }

    // ==================== 成团流转（B 版） ====================

    /** 名额满 → waiting（而非 formed），且尚未生成行程。 */
    @Test
    void approveFullTurnsWaiting() throws Exception {
        Long rid = insertRecruit("recruiting", 1, null, LocalDateTime.now().plusDays(1));
        apply(rid, u1Token);
        approve(applicationId(rid, USER1), ownerToken);
        assertEquals("waiting", recruitStatus(rid), "名额满应先转 waiting");
        assertEquals(0L, tripCount(rid), "满员时不应生成行程");
    }

    /** 截止时间到（formTrip）→ formed + 生成行程 + 草案解析成天/地点项。 */
    @Test
    void formTripCreatesItinerary() throws Exception {
        Object draft = objectMapper.readValue(DRAFT_JSON, Object.class);
        Long rid = insertRecruit("waiting", 1, draft, LocalDateTime.now().minusHours(1));
        // 直接调用成团（模拟定时任务触发）
        TripVO vo = tripService.formTrip(rid);
        assertNotNull(vo);
        assertEquals("formed", recruitStatus(rid));
        Integer dayCnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM trip_day WHERE trip_id = ?", Integer.class, vo.getId());
        assertEquals(2, dayCnt, "草案 2 天应解析成 2 条 trip_day");
        Integer itemCnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM trip_item WHERE trip_id = ?", Integer.class, vo.getId());
        assertEquals(3, itemCnt, "草案 3 个地点项应解析成 3 条 trip_item");
        assertEquals(2, vo.getDays().size());
        assertEquals(2, vo.getDays().get(0).getItems().size());
    }

    /** 无草案 → 按 recruit.days 建空天。 */
    @Test
    void formTripWithoutDraft() {
        Long rid = insertRecruit("waiting", 1, null, LocalDateTime.now().minusHours(1));
        TripVO vo = tripService.formTrip(rid);
        assertNotNull(vo);
        assertEquals(3, vo.getDays().size(), "无草案应按 days=3 建空天");
        assertEquals(0, vo.getDays().get(0).getItems().size());
    }

    /** 定时任务：仅处理已过截止时间的 waiting 招募。 */
    @Test
    void formExpiredTripsTask() {
        Long expired = insertRecruit("waiting", 1, null, LocalDateTime.now().minusHours(1));
        Long future = insertRecruit("waiting", 1, null, LocalDateTime.now().plusHours(1));
        tripFormedTask.formExpiredTrips();
        assertEquals("formed", recruitStatus(expired), "已过截止时间应成团");
        assertEquals("waiting", recruitStatus(future), "未过截止时间应保持 waiting");
    }

    // ==================== 权限 ====================

    /** 成员可读、非成员 403。 */
    @Test
    void detailReadable() throws Exception {
        Long rid = insertRecruit("waiting", 1, null, LocalDateTime.now().minusHours(1));
        TripVO vo = tripService.formTrip(rid);
        // user1 非成员 → 403
        mockMvc.perform(get("/api/trip/" + vo.getId())
                        .header("Authorization", "Bearer " + u1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(403));
        // 团主可读
        MvcResult res = mockMvc.perform(get("/api/trip/" + vo.getId())
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("data");
        assertEquals(vo.getId().longValue(), data.get("id").asLong());
    }

    /** 非团主编辑（成员尝试加天）→ 403。 */
    @Test
    void editByNonOwnerForbidden() throws Exception {
        Long rid = insertRecruit("waiting", 1, null, LocalDateTime.now().minusHours(1));
        TripVO vo = tripService.formTrip(rid);
        mockMvc.perform(post("/api/trip/" + vo.getId() + "/day")
                        .header("Authorization", "Bearer " + u1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Day4\",\"remark\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(403));
    }

    // ==================== 天 CRUD ====================

    /** 加天：day_index 递增。 */
    @Test
    void addDay() throws Exception {
        Long rid = insertRecruit("waiting", 1, null, LocalDateTime.now().minusHours(1));
        TripVO vo = tripService.formTrip(rid);
        MvcResult res = mockMvc.perform(post("/api/trip/" + vo.getId() + "/day")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Day4 阳朔\",\"remark\":\"加一天\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("data");
        assertEquals(4, data.get("dayIndex").asInt(), "新增天 day_index 应为 4");
    }

    /** 删天：至少保留 1 天。 */
    @Test
    void deleteDayKeepOne() throws Exception {
        Long rid = insertRecruit("waiting", 1, null, LocalDateTime.now().minusHours(1));
        TripVO vo = tripService.formTrip(rid);
        long day1 = vo.getDays().get(0).getId();
        long day2 = vo.getDays().get(1).getId();
        long day3 = vo.getDays().get(2).getId();
        // 删掉 2 天，剩 1 天
        mockMvc.perform(delete("/api/trip/" + vo.getId() + "/day/" + day2)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
        mockMvc.perform(delete("/api/trip/" + vo.getId() + "/day/" + day3)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
        // 再删最后 1 天 → 400
        mockMvc.perform(delete("/api/trip/" + vo.getId() + "/day/" + day1)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    // ==================== 地点项 CRUD + 排序 ====================

    /** 地点项新增/修改/删除。 */
    @Test
    void itemCrud() throws Exception {
        Long rid = insertRecruit("waiting", 1, null, LocalDateTime.now().minusHours(1));
        TripVO vo = tripService.formTrip(rid);
        long dayId = vo.getDays().get(0).getId();
        // 新增
        MvcResult addRes = mockMvc.perform(post("/api/trip/" + vo.getId() + "/item")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayId\":" + dayId + ",\"name\":\"象鼻山\",\"itemType\":\"spot\",\"cost\":75,\"remark\":\"门票\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        long itemId = objectMapper.readTree(addRes.getResponse().getContentAsByteArray())
                .get("data").get("id").asLong();
        // 修改
        mockMvc.perform(put("/api/trip/" + vo.getId() + "/item/" + itemId)
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"象鼻山公园\",\"itemType\":\"spot\",\"cost\":80}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
        String name = jdbcTemplate.queryForObject(
                "SELECT name FROM trip_item WHERE id = ?", String.class, itemId);
        assertEquals("象鼻山公园", name);
        // 删除
        mockMvc.perform(delete("/api/trip/" + vo.getId() + "/item/" + itemId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
        Long cnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM trip_item WHERE id = ?", Long.class, itemId);
        assertEquals(0L, cnt);
    }

    /** 排序：按新顺序持久化 sort_order。 */
    @Test
    void reorderItems() throws Exception {
        Object draft = objectMapper.readValue(DRAFT_JSON, Object.class);
        Long rid = insertRecruit("waiting", 1, draft, LocalDateTime.now().minusHours(1));
        TripVO vo = tripService.formTrip(rid);
        Long dayId = vo.getDays().get(0).getId();
        long item1 = vo.getDays().get(0).getItems().get(0).getId();
        long item2 = vo.getDays().get(0).getItems().get(1).getId();
        // 反转顺序：item2 在前
        mockMvc.perform(post("/api/trip/" + vo.getId() + "/items/reorder")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayId\":" + dayId + ",\"itemIds\":[" + item2 + "," + item1 + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
        int sort1 = jdbcTemplate.queryForObject(
                "SELECT sort_order FROM trip_item WHERE id = ?", Integer.class, item1);
        int sort2 = jdbcTemplate.queryForObject(
                "SELECT sort_order FROM trip_item WHERE id = ?", Integer.class, item2);
        assertTrue(sort2 < sort1, "反转后 item2 的 sort_order 应小于 item1");
    }
}
