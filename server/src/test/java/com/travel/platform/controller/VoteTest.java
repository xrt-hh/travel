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
import java.time.format.DateTimeFormatter;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 投票裁决（P3 模块 D · T3.9~T3.11）集成测试。
 * 覆盖：团主发起直接投票 / 成员发起需批准 / 批准与驳回 / 一人一票不可改 /
 * 截止前票数脱敏、截止后揭晓 / 相对多数 / 平票成员不生效、团主可决定 /
 * 发起人确认写入行程并生成新版本 / 冻结期间编辑拦截。
 */
@SpringBootTest
@AutoConfigureMockMvc
class VoteTest {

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

    private static final long OWNER_ID = 83001L;
    private static final long USER1 = 83002L; // 正式成员
    private static final long USER2 = 83003L; // 正式成员

    private String ownerToken;
    private String u1Token;
    private String u2Token;

    private static final String DRAFT_JSON = "{\"days\":["
            + "{\"dayIndex\":1,\"title\":\"Day1 桂林\",\"items\":[{\"name\":\"象鼻山\",\"itemType\":\"spot\",\"remark\":\"门票\"}]}"
            + "]}";
    private static final DateTimeFormatter DEADLINE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    @BeforeEach
    void setup() {
        ownerToken = jwtUtil.generateToken(OWNER_ID, "user");
        u1Token = jwtUtil.generateToken(USER1, "user");
        u2Token = jwtUtil.generateToken(USER2, "user");
        jdbcTemplate.update("DELETE FROM vote_ballot WHERE vote_id IN (SELECT id FROM vote WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DV%')))");
        jdbcTemplate.update("DELETE FROM vote_option WHERE vote_id IN (SELECT id FROM vote WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DV%')))");
        jdbcTemplate.update("DELETE FROM vote WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DV%'))");
        jdbcTemplate.update("DELETE FROM rollback_request WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DV%'))");
        jdbcTemplate.update("DELETE FROM trip_version WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DV%'))");
        jdbcTemplate.update("DELETE FROM edit_lock WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DV%'))");
        jdbcTemplate.update("DELETE FROM trip_item WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DV%'))");
        jdbcTemplate.update("DELETE FROM trip_day WHERE trip_id IN (SELECT id FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DV%'))");
        jdbcTemplate.update("DELETE FROM trip WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DV%')");
        jdbcTemplate.update("DELETE FROM waitlist WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DV%')");
        jdbcTemplate.update("DELETE FROM member WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DV%')");
        jdbcTemplate.update("DELETE FROM application WHERE recruit_id IN (SELECT id FROM recruit WHERE title LIKE 'T3DV%')");
        jdbcTemplate.update("DELETE FROM recruit WHERE title LIKE 'T3DV%'");
    }

    // ==================== 辅助 ====================

    private Long insertRecruit() {
        Recruit r = new Recruit();
        r.setOwnerId(OWNER_ID);
        r.setRecruitType("normal");
        r.setTitle("T3DV投票测试-" + System.nanoTime());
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
        r.setQuota(5);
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

    private String futureDeadline() {
        return LocalDateTime.now().plusHours(1).format(DEADLINE_FMT);
    }

    private long createVote(Long tripId, Long dayId, String token, String... names) throws Exception {
        StringBuilder opts = new StringBuilder();
        for (int i = 0; i < names.length; i++) {
            if (i > 0) {
                opts.append(",");
            }
            opts.append("{\"name\":\"").append(names[i]).append("\"}");
        }
        String body = "{\"dayId\":" + dayId + ",\"deadline\":\"" + futureDeadline() + "\",\"options\":[" + opts + "]}";
        MvcResult res = mockMvc.perform(post("/api/trip/" + tripId + "/vote")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("data").get("id").asLong();
    }

    private List<Long> optionIds(long voteId) {
        return jdbcTemplate.queryForList(
                "SELECT id FROM vote_option WHERE vote_id = ? ORDER BY sort_order", Long.class, voteId);
    }

    private void ballot(long voteId, String token, long optionId) throws Exception {
        mockMvc.perform(post("/api/vote/" + voteId + "/ballot")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"optionId\":" + optionId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    private void expire(long voteId) {
        // 同时回拨 created_at，满足 chk_vote_deadline（deadline > created_at）
        jdbcTemplate.update("UPDATE vote SET created_at = ?, deadline = ? WHERE id = ?",
                LocalDateTime.now().minusMinutes(2), LocalDateTime.now().minusMinutes(1), voteId);
    }

    private String voteStatus(long voteId) {
        return jdbcTemplate.queryForObject("SELECT status FROM vote WHERE id = ?", String.class, voteId);
    }

    private long resultOptionId(long voteId) {
        Long r = jdbcTemplate.queryForObject("SELECT result_option_id FROM vote WHERE id = ?", Long.class, voteId);
        return r == null ? 0 : r;
    }

    private int versionSeq(Long tripId) {
        return jdbcTemplate.queryForObject("SELECT version_seq FROM trip WHERE id = ?", Integer.class, tripId);
    }

    private int itemCount(Long tripId) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM trip_item WHERE trip_id = ?", Integer.class, tripId);
    }

    // ==================== 发起 ====================

    @Test
    void ownerCreateVotesDirectly() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = form(rid);
        long voteId = createVote(vo.getId(), vo.getDays().get(0).getId(), ownerToken, "A", "B");
        assertEquals("voting", voteStatus(voteId));
        assertEquals(2, optionIds(voteId).size());
    }

    @Test
    void memberCreateNeedsApproval() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = form(rid);
        addMember(rid, USER1);
        long voteId = createVote(vo.getId(), vo.getDays().get(0).getId(), u1Token, "A", "B");
        assertEquals("pending_approval", voteStatus(voteId));
    }

    @Test
    void approveMovesToVoting() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = form(rid);
        addMember(rid, USER1);
        long voteId = createVote(vo.getId(), vo.getDays().get(0).getId(), u1Token, "A", "B");
        mockMvc.perform(post("/api/vote/" + voteId + "/approve")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.status").value("voting"))
                .andExpect(jsonPath("$.data.approvalStatus").value("approved"));
    }

    @Test
    void rejectVoteInvalid() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = form(rid);
        addMember(rid, USER1);
        long voteId = createVote(vo.getId(), vo.getDays().get(0).getId(), u1Token, "A", "B");
        mockMvc.perform(post("/api/vote/" + voteId + "/reject")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("invalid"))
                .andExpect(jsonPath("$.data.approvalStatus").value("rejected"));
    }

    // ==================== 投票 ====================

    @Test
    void ballotOnePersonOneVote() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = form(rid);
        addMember(rid, USER1);
        long voteId = createVote(vo.getId(), vo.getDays().get(0).getId(), ownerToken, "A", "B");
        long optionA = optionIds(voteId).get(0);
        ballot(voteId, ownerToken, optionA);
        // 重复投 → 400
        mockMvc.perform(post("/api/vote/" + voteId + "/ballot")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"optionId\":" + optionA + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void ballotCountHiddenBeforeDeadline() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = form(rid);
        addMember(rid, USER1);
        long voteId = createVote(vo.getId(), vo.getDays().get(0).getId(), ownerToken, "A", "B");
        long optionA = optionIds(voteId).get(0);
        ballot(voteId, ownerToken, optionA);

        MvcResult res = mockMvc.perform(get("/api/vote/" + voteId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.votedCount").value(1))
                .andExpect(jsonPath("$.data.myOptionId").value(optionA))
                .andReturn();
        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("data");
        // 截止前票数脱敏：各选项 voteCount 为 null
        assertTrue(data.get("options").get(0).get("voteCount").isNull(), "截止前 voteCount 应脱敏为 null");
    }

    // ==================== 结算 ====================

    @Test
    void relativeMajoritySettles() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = form(rid);
        addMember(rid, USER1);
        addMember(rid, USER2);
        long voteId = createVote(vo.getId(), vo.getDays().get(0).getId(), ownerToken, "A", "B");
        List<Long> opts = optionIds(voteId);
        ballot(voteId, ownerToken, opts.get(0)); // A
        ballot(voteId, u1Token, opts.get(0));    // A
        ballot(voteId, u2Token, opts.get(1));    // B
        expire(voteId);

        // 详情触发懒结算
        MvcResult res = mockMvc.perform(get("/api/vote/" + voteId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals("closed", voteStatus(voteId));
        assertEquals(opts.get(0), resultOptionId(voteId));
        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("data");
        // 截止后揭晓：A=2, B=1
        assertEquals(2, data.get("options").get(0).get("voteCount").asInt());
        assertEquals(1, data.get("options").get(1).get("voteCount").asInt());
    }

    @Test
    void tieMemberInvalid() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = form(rid);
        addMember(rid, USER1);
        addMember(rid, USER2);
        long voteId = createVote(vo.getId(), vo.getDays().get(0).getId(), u1Token, "A", "B");
        // 团主批准成员发起的投票
        mockMvc.perform(post("/api/vote/" + voteId + "/approve")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk());
        List<Long> opts = optionIds(voteId);
        ballot(voteId, ownerToken, opts.get(0)); // A
        ballot(voteId, u2Token, opts.get(1));    // B
        expire(voteId);

        mockMvc.perform(get("/api/vote/" + voteId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk());
        assertEquals("invalid", voteStatus(voteId));
    }

    @Test
    void tieOwnerDecideThenConfirm() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = form(rid);
        addMember(rid, USER1);
        long voteId = createVote(vo.getId(), vo.getDays().get(0).getId(), ownerToken, "A", "B");
        List<Long> opts = optionIds(voteId);
        ballot(voteId, ownerToken, opts.get(0)); // A
        ballot(voteId, u1Token, opts.get(1));    // B
        expire(voteId);

        // 结算 → closed（团主发起平票，待团主决定）
        mockMvc.perform(get("/api/vote/" + voteId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk());
        assertEquals("closed", voteStatus(voteId));
        assertEquals(0, resultOptionId(voteId));

        // 团主决定选 B
        mockMvc.perform(post("/api/vote/" + voteId + "/decide")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"optionId\":" + opts.get(1) + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
        assertEquals(opts.get(1), resultOptionId(voteId));

        // 发起人（团主）确认生效
        mockMvc.perform(post("/api/vote/" + voteId + "/confirm")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("effective"));
        assertEquals("effective", voteStatus(voteId));
    }

    @Test
    void confirmWritesAndVersions() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = form(rid);
        addMember(rid, USER1);
        addMember(rid, USER2);
        int beforeItems = itemCount(vo.getId());
        long voteId = createVote(vo.getId(), vo.getDays().get(0).getId(), ownerToken, "A", "B");
        List<Long> opts = optionIds(voteId);
        ballot(voteId, ownerToken, opts.get(0)); // A
        ballot(voteId, u1Token, opts.get(0));    // A
        ballot(voteId, u2Token, opts.get(1));    // B
        expire(voteId);

        mockMvc.perform(get("/api/vote/" + voteId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk());
        assertEquals("closed", voteStatus(voteId));

        mockMvc.perform(post("/api/vote/" + voteId + "/confirm")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("effective"));

        // 写入行程：新增 1 个地点项（胜出 A）
        assertEquals(beforeItems + 1, itemCount(vo.getId()));
        // 生成新版本 v2
        assertEquals(2, versionSeq(vo.getId()));
    }

    // ==================== 冻结 ====================

    @Test
    void frozenDayBlocksEdit() throws Exception {
        Long rid = insertRecruit();
        TripVO vo = form(rid);
        long dayId = vo.getDays().get(0).getId();
        createVote(vo.getId(), dayId, ownerToken, "A", "B");

        mockMvc.perform(post("/api/trip/" + vo.getId() + "/item")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayId\":" + dayId + ",\"name\":\"新地点\",\"itemType\":\"spot\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }
}
