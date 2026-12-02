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
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 管理员登录 + 招募审核集成测试（HTTP 层）。
 * 覆盖 T5.1/T5.2 验收：管理员登录、普通用户 403、游客 401、待审核列表（含体检）、通过、驳回。
 * 测试自造管理员账号（admin/admin123456，role=admin）与普通用户。
 */
@SpringBootTest
@AutoConfigureMockMvc
class AdminAuditTest {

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

    @Autowired
    private BCryptPasswordEncoder passwordEncoder;

    private static final String ADMIN_PHONE = "admin";
    private static final String ADMIN_PWD = "admin123456";
    private static final String USER_PHONE = "13900000001";

    @BeforeEach
    void setup() {
        jdbcTemplate.update("DELETE FROM user WHERE phone IN (?, ?)", ADMIN_PHONE, USER_PHONE);
        jdbcTemplate.update("DELETE FROM recruit WHERE title LIKE 'T52A%'");
        insertUser(ADMIN_PHONE, ADMIN_PWD, "admin", "管理员");
        insertUser(USER_PHONE, "test123456", "user", "测试用户");
    }

    private void insertUser(String phone, String pwd, String role, String nickname) {
        jdbcTemplate.update(
                "INSERT INTO user (phone, password, nickname, role, status) VALUES (?, ?, ?, ?, 1)",
                phone, passwordEncoder.encode(pwd), nickname, role);
    }

    private Long insertRecruit(String status, String desc) {
        Recruit r = new Recruit();
        r.setOwnerId(2L);
        r.setRecruitType("normal");
        r.setTitle("T52A审核测试-" + System.nanoTime());
        r.setDescription(desc);
        r.setCoverUrl("http://cover/audit.jpg");
        r.setDestinationId(1L);
        r.setDestinationVisible(1);
        r.setDraftVisible(1);
        r.setBudgetMin(200);
        r.setBudgetMax(500);
        r.setDays(2);
        r.setStartDate(LocalDate.of(2026, 5, 1));
        r.setEndDate(LocalDate.of(2026, 5, 2));
        r.setRecruitDeadline(LocalDateTime.of(2026, 4, 25, 12, 0));
        r.setQuota(6);
        r.setBackupConfirmHours(24);
        r.setStatus(status);
        r.setRevealed(0);
        r.setViewCount(0);
        recruitMapper.insert(r);
        return r.getId();
    }

    private String adminToken() throws Exception {
        MvcResult res = mockMvc.perform(post("/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + ADMIN_PHONE + "\",\"password\":\"" + ADMIN_PWD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsByteArray())
                .get("data").get("token").asText();
    }

    /** 管理员登录成功，返回 token。 */
    @Test
    void adminLoginSuccess() throws Exception {
        MvcResult res = mockMvc.perform(post("/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"admin\",\"password\":\"admin123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("data");
        assertTrue(data.get("token").asText().length() > 0, "应返回 token");
        assertEquals("admin", data.get("user").get("phone").asText());
    }

    /** 普通用户登录后台 → 403 非管理员。 */
    @Test
    void normalUserLoginForbidden() throws Exception {
        mockMvc.perform(post("/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + USER_PHONE + "\",\"password\":\"test123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(403));
    }

    /** 游客（无 token）访问审核接口 → 401。 */
    @Test
    void guestForbidden() throws Exception {
        mockMvc.perform(get("/admin/recruit/pending"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401));
    }

    /** 普通用户 token 访问审核接口 → 403（JwtInterceptor 通过但 AdminInterceptor 拦截）。 */
    @Test
    void normalUserTokenForbidden() throws Exception {
        String token = jwtUtil.generateToken(90002L, "user");
        mockMvc.perform(get("/admin/recruit/pending")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(403));
    }

    /** 待审核列表：返回 pending 招募，附带体检问题。 */
    @Test
    void pendingListWithIssues() throws Exception {
        Long id = insertRecruit("pending", null); // description 为空 → 体检命中「描述为空」
        String token = adminToken();
        MvcResult res = mockMvc.perform(get("/admin/recruit/pending")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode arr = objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("data");
        JsonNode target = null;
        for (JsonNode n : arr) {
            if (n.get("id").asLong() == id) {
                target = n;
                break;
            }
        }
        assertTrue(target != null, "待审核列表应包含该招募");
        boolean hasDescIssue = StreamSupport.stream(target.get("issues").spliterator(), false)
                .anyMatch(i -> "描述为空".equals(i.asText()));
        assertTrue(hasDescIssue, "体检应命中「描述为空」");
    }

    /** 审核通过：pending → recruiting。 */
    @Test
    void approve() throws Exception {
        Long id = insertRecruit("pending", "正常描述");
        String token = adminToken();
        mockMvc.perform(post("/admin/recruit/" + id + "/approve")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM recruit WHERE id = ?", String.class, id);
        assertEquals("recruiting", status);
    }

    /** 审核驳回：pending → draft + 驳回理由。 */
    @Test
    void reject() throws Exception {
        Long id = insertRecruit("pending", "正常描述");
        String token = adminToken();
        mockMvc.perform(post("/admin/recruit/" + id + "/reject")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"描述过于简略\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
        String row = jdbcTemplate.queryForObject(
                "SELECT status, reject_reason FROM recruit WHERE id = ?",
                (rs, i) -> rs.getString("status") + "|" + rs.getString("reject_reason"), id);
        assertEquals("draft|描述过于简略", row);
    }

    /** 驳回理由为空 → 400 参数校验。 */
    @Test
    void rejectEmptyReason() throws Exception {
        Long id = insertRecruit("pending", "正常描述");
        String token = adminToken();
        mockMvc.perform(post("/admin/recruit/" + id + "/reject")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }
}
