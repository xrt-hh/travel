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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 编辑锁（P3 模块 C）集成测试。
 * 覆盖：加锁成功、同键他人冲突、心跳续期、释放后他人可加、过期可抢、保存兜底、成员可加锁。
 */
@SpringBootTest
@AutoConfigureMockMvc
class EditLockTest {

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
    private static final long USER1 = 82002L;
    private static final long USER2 = 82003L;

    private String ownerToken;
    private String u1Token;
    private String u2Token;

    private static final String DRAFT_JSON = "{\"days\":["
            + "{\"dayIndex\":1,\"title\":\"Day1\",\"items\":[{\"name\":\"象鼻山\",\"itemType\":\"spot\"}]}"
            + "]}";

    @BeforeEach
    void setup() {
        ownerToken = jwtUtil.generateToken(OWNER_ID, "user");
        u1Token = jwtUtil.generateToken(USER1, "user");
        u2Token = jwtUtil.generateToken(USER2, "user");
        jdbcTemplate.update("DELETE FROM trip_version WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3C%'))");
        jdbcTemplate.update("DELETE FROM edit_lock WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3C%'))");
        jdbcTemplate.update("DELETE FROM trip_item WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3C%'))");
        jdbcTemplate.update("DELETE FROM trip_day WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3C%'))");
        jdbcTemplate.update("DELETE FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3C%')");
        jdbcTemplate.update("DELETE FROM waitlist WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3C%')");
        jdbcTemplate.update("DELETE FROM member WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3C%')");
        jdbcTemplate.update("DELETE FROM application WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3C%')");
        jdbcTemplate.update("DELETE FROM recruit WHERE title LIKE 'T3C%'");
    }

    private Long insertRecruit() {
        Recruit r = new Recruit();
        r.setOwnerId(OWNER_ID);
        r.setRecruitType("normal");
        r.setTitle("T3C锁测试-" + System.nanoTime());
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

    private long acquire(Long tripId, long dayId, String timeSlot, String token) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/trip/" + tripId + "/lock")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayId\":" + dayId + (timeSlot == null ? "" : ",\"timeSlot\":\"" + timeSlot + "\"") + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("data").get("id").asLong();
    }

    private LocalDateTime expireTime(long lockId) {
        return jdbcTemplate.queryForObject("SELECT expire_time FROM edit_lock WHERE id = ?", LocalDateTime.class, lockId);
    }

    // ==================== 加锁 / 冲突 ====================

    @Test
    void acquireLockSuccess() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = tripService.formTrip(rid);
        long dayId = vo.getDays().get(0).getId();
        MvcResult res = mockMvc.perform(post("/api/trip/" + vo.getId() + "/lock")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayId\":" + dayId + ",\"timeSlot\":\"09:00-11:00\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("data");
        assertTrue(data.get("id").asLong() > 0);
        assertEquals("09:00-11:00", data.get("timeSlot").asText());
        assertTrue(data.get("remainingSeconds").asLong() > 0, "锁应有正剩余秒数");
    }

    @Test
    void acquireConflictByOther() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = tripService.formTrip(rid);
        addMember(rid, USER1);
        addMember(rid, USER2);
        long dayId = vo.getDays().get(0).getId();
        acquire(vo.getId(), dayId, "09:00-11:00", u1Token);
        mockMvc.perform(post("/api/trip/" + vo.getId() + "/lock")
                        .header("Authorization", "Bearer " + u2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayId\":" + dayId + ",\"timeSlot\":\"09:00-11:00\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(409));
    }

    @Test
    void memberCanAcquireLock() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = tripService.formTrip(rid);
        addMember(rid, USER1);
        long dayId = vo.getDays().get(0).getId();
        mockMvc.perform(post("/api/trip/" + vo.getId() + "/lock")
                        .header("Authorization", "Bearer " + u1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayId\":" + dayId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    // ==================== 续期 / 释放 ====================

    @Test
    void heartbeatExtendsExpire() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = tripService.formTrip(rid);
        long dayId = vo.getDays().get(0).getId();
        long lockId = acquire(vo.getId(), dayId, "09:00-11:00", ownerToken);
        Thread.sleep(1100);
        LocalDateTime before = expireTime(lockId);
        mockMvc.perform(put("/api/trip/" + vo.getId() + "/lock/" + lockId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
        LocalDateTime after = expireTime(lockId);
        assertTrue(after.isAfter(before), "心跳续期后过期时间应后移");
    }

    @Test
    void releaseThenOthersAcquire() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = tripService.formTrip(rid);
        addMember(rid, USER1);
        addMember(rid, USER2);
        long dayId = vo.getDays().get(0).getId();
        long lockId = acquire(vo.getId(), dayId, "09:00-11:00", u1Token);
        mockMvc.perform(delete("/api/trip/" + vo.getId() + "/lock/" + lockId)
                        .header("Authorization", "Bearer " + u1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
        mockMvc.perform(post("/api/trip/" + vo.getId() + "/lock")
                        .header("Authorization", "Bearer " + u2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayId\":" + dayId + ",\"timeSlot\":\"09:00-11:00\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    // ==================== 过期懒清理 ====================

    @Test
    void expiredLockCanBeReacquired() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = tripService.formTrip(rid);
        addMember(rid, USER1);
        addMember(rid, USER2);
        long dayId = vo.getDays().get(0).getId();
        long lockId = acquire(vo.getId(), dayId, "14:00-16:00", u1Token);
        // 模拟过期：lock_time 与 expire_time 一起前移，保持 CHECK(expire_time > lock_time)
        jdbcTemplate.update("UPDATE edit_lock SET lock_time = ?, expire_time = ? WHERE id = ?",
                LocalDateTime.now().minusMinutes(10), LocalDateTime.now().minusMinutes(5), lockId);
        mockMvc.perform(post("/api/trip/" + vo.getId() + "/lock")
                        .header("Authorization", "Bearer " + u2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayId\":" + dayId + ",\"timeSlot\":\"14:00-16:00\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    // ==================== 保存兜底 ====================

    @Test
    void updateItemBlockedByOthersLock() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = tripService.formTrip(rid);
        addMember(rid, USER1);
        addMember(rid, USER2);
        long dayId = vo.getDays().get(0).getId();
        long itemId = vo.getDays().get(0).getItems().get(0).getId();
        // USER1 锁住整日
        acquire(vo.getId(), dayId, null, u1Token);
        // USER2 修改该地点项（无时间 → 整日时段）→ 被 USER1 锁拦截
        mockMvc.perform(put("/api/trip/" + vo.getId() + "/item/" + itemId)
                        .header("Authorization", "Bearer " + u2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"象鼻山公园\",\"itemType\":\"spot\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(409));
    }

    @Test
    void listLocksReturnsValidOnes() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = tripService.formTrip(rid);
        long dayId = vo.getDays().get(0).getId();
        acquire(vo.getId(), dayId, "09:00-11:00", ownerToken);
        mockMvc.perform(get("/api/trip/" + vo.getId() + "/locks")
                        .param("dayId", String.valueOf(dayId))
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].timeSlot").value("09:00-11:00"));
    }
}
