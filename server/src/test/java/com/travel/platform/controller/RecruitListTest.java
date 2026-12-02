package com.travel.platform.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travel.platform.entity.Recruit;
import com.travel.platform.entity.RecruitTag;
import com.travel.platform.entity.Tag;
import com.travel.platform.mapper.RecruitMapper;
import com.travel.platform.mapper.RecruitTagMapper;
import com.travel.platform.mapper.TagMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 招募列表接口集成测试（HTTP 层，游客可读）。
 * 覆盖 T1.8 验收：6 维度筛选、3 排序、搜索（不搜目的地）、探索式脱敏、分页。
 * 测试数据自造（tag/recruit/recruit_tag/member），标题用 T18L 前缀隔离，不依赖 seed。
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RecruitListTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private TagMapper tagMapper;

    @Autowired
    private RecruitMapper recruitMapper;

    @Autowired
    private RecruitTagMapper recruitTagMapper;

    private Long tagA, tagB, tagC;
    private Long r1, r2, r3, r4;

    @BeforeAll
    void setup() {
        // 清理本测试历史数据（幂等，防重复运行 unique key 冲突）
        jdbcTemplate.update("DELETE FROM recruit_tag WHERE recruit_id IN "
                + "(SELECT id FROM recruit WHERE title LIKE 'T18L%')");
        jdbcTemplate.update("DELETE FROM recruit_tag WHERE tag_id IN "
                + "(SELECT id FROM tag WHERE name LIKE '测试标签%')");
        jdbcTemplate.update("DELETE FROM `member` WHERE recruit_id IN "
                + "(SELECT id FROM recruit WHERE title LIKE 'T18L%')");
        jdbcTemplate.update("DELETE FROM recruit WHERE title LIKE 'T18L%'");
        jdbcTemplate.update("DELETE FROM tag WHERE name LIKE '测试标签%'");

        tagA = insertTag("测试标签A", "red");
        tagB = insertTag("测试标签B", "blue");
        tagC = insertTag("测试标签C", "green");

        r1 = insertRecruit("normal", "T18L桂林山水游", "漓江竹筏漂流", 300, 600, 2,
                LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 2), 4,
                LocalDateTime.of(2026, 1, 1, 0, 0), 1L, 1L, "http://cover/r1.jpg", 1);
        r2 = insertRecruit("normal", "T18L故宫文化游", "穿越历史长河", 800, 1200, 3,
                LocalDate.of(2026, 5, 10), LocalDate.of(2026, 5, 12), 6,
                LocalDateTime.of(2026, 1, 2, 0, 0), 1L, null, "http://cover/r2.jpg", 1);
        r3 = insertRecruit("explore", "T18L神秘之旅", "隐藏的惊喜目的地", 1000, 2000, 5,
                LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), 2,
                LocalDateTime.of(2026, 1, 3, 0, 0), 2L, 2L, "http://cover/secret.jpg", 0);
        r4 = insertRecruit("normal", "T18L三亚度假", "阳光沙滩海浪", 1500, 2500, 4,
                LocalDate.of(2026, 6, 15), LocalDate.of(2026, 6, 18), 8,
                LocalDateTime.of(2026, 1, 4, 0, 0), 3L, 3L, "http://cover/r4.jpg", 1);

        bind(r1, tagA);
        bind(r2, tagA);
        bind(r2, tagB);
        bind(r3, tagB);
        bind(r4, tagC);

        // member：r1 正式 3（owner+2），r2 正式 6（满），r3 正式 1，r4 正式 3 + 候补 2
        addMember(r1, 1L, "owner"); addMember(r1, 2L, "member"); addMember(r1, 3L, "member");
        addMember(r2, 1L, "owner"); addMember(r2, 2L, "member"); addMember(r2, 3L, "member");
        addMember(r2, 4L, "member"); addMember(r2, 5L, "member"); addMember(r2, 6L, "member");
        addMember(r3, 2L, "owner");
        addMember(r4, 3L, "owner"); addMember(r4, 2L, "member"); addMember(r4, 4L, "member");
        addMember(r4, 7L, "backup"); addMember(r4, 8L, "backup");
    }

    private Long insertTag(String name, String color) {
        Tag t = new Tag();
        t.setName(name);
        t.setTagType("theme");
        t.setColor(color);
        t.setSortOrder(100);
        t.setStatus(1);
        tagMapper.insert(t);
        return t.getId();
    }

    private Long insertRecruit(String type, String title, String desc, int bmin, int bmax, int days,
                               LocalDate start, LocalDate end, int quota, LocalDateTime createdAt,
                               long ownerId, Long destId, String cover, int revealed) {
        Recruit r = new Recruit();
        r.setOwnerId(ownerId);
        r.setRecruitType(type);
        r.setTitle(title);
        r.setDescription(desc);
        r.setCoverUrl(cover);
        r.setDestinationId(destId);
        r.setDestinationVisible("explore".equals(type) ? 0 : 1);
        r.setDraftVisible("explore".equals(type) ? 0 : 1);
        r.setBudgetMin(bmin);
        r.setBudgetMax(bmax);
        r.setDays(days);
        r.setStartDate(start);
        r.setEndDate(end);
        r.setRecruitDeadline(start.atStartOfDay().minusDays(7));
        r.setQuota(quota);
        r.setBackupConfirmHours(24);
        r.setStatus("recruiting");
        r.setRevealed(revealed);
        r.setViewCount(0);
        r.setCreatedAt(createdAt);
        recruitMapper.insert(r);
        return r.getId();
    }

    private void bind(Long recruitId, Long tagId) {
        RecruitTag rt = new RecruitTag();
        rt.setRecruitId(recruitId);
        rt.setTagId(tagId);
        recruitTagMapper.insert(rt);
    }

    private void addMember(Long recruitId, Long userId, String role) {
        jdbcTemplate.update("INSERT INTO `member` (recruit_id, user_id, member_role) VALUES (?, ?, ?)",
                recruitId, userId, role);
    }

    /** 请求列表，返回 records 中的 id 列表（按返回顺序）。 */
    private List<Long> fetchIds(Object... kv) throws Exception {
        MockHttpServletRequestBuilder builder = get("/api/recruit/list");
        for (int i = 0; i < kv.length; i += 2) {
            builder = builder.param(String.valueOf(kv[i]), String.valueOf(kv[i + 1]));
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

    /** 标签列表接口：游客可读，含自造主题标签。 */
    @Test
    @Order(1)
    void tagListReadable() throws Exception {
        MvcResult res = mockMvc.perform(get("/api/tag/list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("data");
        boolean found = StreamSupport.stream(data.spliterator(), false)
                .anyMatch(t -> "测试标签A".equals(t.get("name").asText()));
        assertTrue(found, "标签列表应包含自造主题标签");
    }

    /** 默认排序：最新发布（created_at 倒序）。 */
    @Test
    @Order(2)
    void defaultSortLatest() throws Exception {
        assertEquals(List.of(r4, r3, r2, r1), fetchIds("keyword", "T18L"));
    }

    /** 排序：即将出发（start_date 升序）。 */
    @Test
    @Order(3)
    void sortSoonest() throws Exception {
        assertEquals(List.of(r2, r1, r4, r3), fetchIds("keyword", "T18L", "sort", "soonest"));
    }

    /** 排序：最热门（报名人数=正式+候补 降序，人数同按发布时间）。 */
    @Test
    @Order(4)
    void sortHottest() throws Exception {
        assertEquals(List.of(r2, r4, r1, r3), fetchIds("keyword", "T18L", "sort", "hottest"));
    }

    /** 维度1：主题标签单选。 */
    @Test
    @Order(5)
    void filterBySingleTag() throws Exception {
        assertEquals(Set.of(r1, r2), new HashSet<>(fetchIds("keyword", "T18L", "tagIds", String.valueOf(tagA))));
    }

    /** 维度1：主题标签多选（OR，任一命中）。 */
    @Test
    @Order(6)
    void filterByMultipleTagsOr() throws Exception {
        assertEquals(Set.of(r1, r2, r3),
                new HashSet<>(fetchIds("keyword", "T18L", "tagIds", tagA + "," + tagB)));
    }

    /** 维度2：招募类型 explore。 */
    @Test
    @Order(7)
    void filterByType() throws Exception {
        assertEquals(List.of(r3), fetchIds("keyword", "T18L", "recruitType", "explore"));
    }

    /** 维度3：出发日期区间。 */
    @Test
    @Order(8)
    void filterByDateRange() throws Exception {
        assertEquals(Set.of(r1, r4), new HashSet<>(fetchIds("keyword", "T18L",
                "startDateFrom", "2026-06-01", "startDateTo", "2026-06-30")));
    }

    /** 维度4：天数区间（>= 4 天）。 */
    @Test
    @Order(9)
    void filterByDaysMin() throws Exception {
        assertEquals(Set.of(r3, r4), new HashSet<>(fetchIds("keyword", "T18L", "daysMin", "4")));
    }

    /** 维度5：预算区间（交集语义）。 */
    @Test
    @Order(10)
    void filterByBudget() throws Exception {
        assertEquals(Set.of(r2, r3, r4), new HashSet<>(fetchIds("keyword", "T18L",
                "budgetMin", "700", "budgetMax", "1500")));
    }

    /** 维度6：名额状态 full（已满）。 */
    @Test
    @Order(11)
    void filterQuotaFull() throws Exception {
        assertEquals(List.of(r2), fetchIds("keyword", "T18L", "quotaStatus", "full"));
    }

    /** 维度6：名额状态 available（仍有名额）。 */
    @Test
    @Order(12)
    void filterQuotaAvailable() throws Exception {
        assertEquals(Set.of(r1, r3, r4), new HashSet<>(fetchIds("keyword", "T18L", "quotaStatus", "available")));
    }

    /** 搜索：命中标题。 */
    @Test
    @Order(13)
    void searchByTitle() throws Exception {
        assertEquals(List.of(r1), fetchIds("keyword", "桂林"));
    }

    /** 搜索：命中描述。 */
    @Test
    @Order(14)
    void searchByDescription() throws Exception {
        assertEquals(List.of(r1), fetchIds("keyword", "竹筏"));
    }

    /** 搜索：命中标签名。 */
    @Test
    @Order(15)
    void searchByTagName() throws Exception {
        assertEquals(Set.of(r2, r3), new HashSet<>(fetchIds("keyword", "测试标签B")));
    }

    /** 搜索：不搜目的地（r1 destination_id=1 青秀山，但标题/描述/标签均无此词）。 */
    @Test
    @Order(16)
    void searchExcludesDestination() throws Exception {
        assertTrue(fetchIds("keyword", "青秀山").isEmpty(), "目的地不应参与搜索");
    }

    /** 探索式未揭晓：列表卡片 destinationId / coverUrl 脱敏为 null。 */
    @Test
    @Order(17)
    void exploreDesensitizedInList() throws Exception {
        MvcResult res = mockMvc.perform(get("/api/recruit/list").param("keyword", "T18L神秘"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode rec = objectMapper.readTree(res.getResponse().getContentAsByteArray())
                .get("data").get("records").get(0);
        assertEquals("explore", rec.get("recruitType").asText());
        assertTrue(rec.get("destinationId").isNull(), "探索式未揭晓 destinationId 应脱敏");
        assertTrue(rec.get("coverUrl").isNull(), "探索式未揭晓 coverUrl 应脱敏");
    }

    /** 分页：pageSize=2 返回 2 条、total=4。 */
    @Test
    @Order(18)
    void pagination() throws Exception {
        MvcResult res = mockMvc.perform(get("/api/recruit/list")
                        .param("keyword", "T18L")
                        .param("pageNum", "1")
                        .param("pageSize", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("data");
        assertEquals(4, data.get("total").asLong());
        assertEquals(2, data.get("records").size());
    }
}
