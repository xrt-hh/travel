package com.travel.platform.controller;

import com.travel.platform.entity.Recruit;
import com.travel.platform.mapper.RecruitMapper;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 探索式脱敏 + 详情接口集成测试（HTTP 层）。
 * 覆盖 T1.6 验收 V2~V5：普通/探索已揭晓不脱敏、探索未揭晓三处 null、
 * 游客（无 token）直调不泄露、view_count 递增、不存在 404。
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class RecruitDetailTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RecruitMapper recruitMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** 直接落库一条招募，可精确控制 recruitType / revealed 状态。 */
    private Recruit insert(String type, int revealed, Long destId, String cover,
                           Object itinerary, int budgetMin, int budgetMax) {
        Recruit r = new Recruit();
        r.setOwnerId(1L);
        r.setRecruitType(type);
        r.setTitle("详情测试-" + System.nanoTime());
        r.setDescription("desc");
        r.setCoverUrl(cover);
        r.setDestinationId(destId);
        r.setDestinationVisible("explore".equals(type) ? 0 : 1);
        r.setDraftItinerary(itinerary);
        r.setDraftVisible("explore".equals(type) ? 0 : 1);
        r.setBudgetMin(budgetMin);
        r.setBudgetMax(budgetMax);
        r.setBudgetDesc("含交通住宿");
        r.setDays(2);
        r.setStartDate(LocalDate.of(2026, 5, 1));
        r.setEndDate(LocalDate.of(2026, 5, 2));
        r.setRecruitDeadline(LocalDateTime.of(2026, 4, 25, 12, 0));
        r.setQuota(6);
        r.setBackupConfirmHours(24);
        r.setStatus("pending");
        r.setRevealed(revealed);
        r.setViewCount(0);
        recruitMapper.insert(r);
        return r; // id 已由 IdType.AUTO 回填
    }

    /** V3：普通招募不脱敏，三处完整返回。 */
    @Test
    @Order(1)
    void normalNotDesensitized() throws Exception {
        Recruit r = insert("normal", 0, 1L, "http://cover/normal.jpg",
                Map.of("day1", "出发"), 200, 500);
        mockMvc.perform(get("/api/recruit/" + r.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.recruitType").value("normal"))
                .andExpect(jsonPath("$.data.destinationId").value(1))
                .andExpect(jsonPath("$.data.coverUrl").value("http://cover/normal.jpg"))
                .andExpect(jsonPath("$.data.draftItinerary.day1").value("出发"));
    }

    /** V2：探索式未揭晓 → 三处 null，预算保留。 */
    @Test
    @Order(2)
    void exploreNotRevealedDesensitized() throws Exception {
        Recruit r = insert("explore", 0, 2L, "http://cover/explore.jpg",
                Map.of("day1", "集合"), 500, 1000);
        mockMvc.perform(get("/api/recruit/" + r.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.recruitType").value("explore"))
                .andExpect(jsonPath("$.data.destinationId").value((Object) null))
                .andExpect(jsonPath("$.data.coverUrl").value((Object) null))
                .andExpect(jsonPath("$.data.draftItinerary").value((Object) null))
                .andExpect(jsonPath("$.data.budgetMin").value(500))
                .andExpect(jsonPath("$.data.budgetMax").value(1000))
                .andExpect(jsonPath("$.data.budgetDesc").value("含交通住宿"));
    }

    /** V3：探索式已揭晓 → 不脱敏，三处完整返回。 */
    @Test
    @Order(3)
    void exploreRevealedNotDesensitized() throws Exception {
        Recruit r = insert("explore", 1, 3L, "http://cover/revealed.jpg",
                Map.of("day1", "集合"), 500, 1000);
        mockMvc.perform(get("/api/recruit/" + r.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.destinationId").value(3))
                .andExpect(jsonPath("$.data.coverUrl").value("http://cover/revealed.jpg"))
                .andExpect(jsonPath("$.data.draftItinerary.day1").value("集合"));
    }

    /** V5：详情访问 view_count 递增（无 token 游客直调也可访问）。 */
    @Test
    @Order(4)
    void viewCountIncrement() throws Exception {
        Recruit r = insert("normal", 0, 1L, "http://cover/count.jpg", null, 200, 500);
        mockMvc.perform(get("/api/recruit/" + r.getId())).andExpect(status().isOk());
        mockMvc.perform(get("/api/recruit/" + r.getId())).andExpect(status().isOk());
        Integer count = jdbcTemplate.queryForObject(
                "SELECT view_count FROM recruit WHERE id = ?", Integer.class, r.getId());
        assertEquals(Integer.valueOf(2), count);
    }

    /** V：不存在的招募 → 404。 */
    @Test
    @Order(5)
    void notFound() throws Exception {
        mockMvc.perform(get("/api/recruit/99999999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(404));
    }
}
