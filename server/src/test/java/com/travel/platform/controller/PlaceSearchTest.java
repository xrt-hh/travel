package com.travel.platform.controller;

import com.travel.platform.util.JwtUtil;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 地点库搜索接口集成测试。
 * 说明：
 *  1. 用后端 DataSource（application-local.yml）连库，@Order(1) 先导入
 *     seed_place_demo.sql（幂等：先清空再导入），绕开命令行 mysql 的密码问题。
 *  2. 后续用例走 MockMvc 完整 HTTP 链路（含 JWT 拦截器），验证搜索三字段、
 *     组合、分页、无 token 401、tags 数组与 lng/lat。
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class PlaceSearchTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @Order(1)
    void importSeedData() throws Exception {
        Path seedPath = Paths.get("..", "数据库设计", "seed_place_demo.sql");
        String content = Files.readString(seedPath, StandardCharsets.UTF_8);

        int start = content.indexOf("INSERT INTO");
        int end = content.indexOf(";", start);
        assertTrue(start >= 0 && end > start, "seed SQL 中未找到 INSERT 语句");
        String insertSql = content.substring(start, end + 1);

        jdbcTemplate.execute("DELETE FROM place");
        jdbcTemplate.execute(insertSql);

        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM place", Integer.class);
        assertEquals(30, count, "导入后 place 表应有 30 条数据");
    }

    private String token() {
        return jwtUtil.generateToken(1L, "user");
    }

    @Test
    @Order(2)
    void searchByName() throws Exception {
        mockMvc.perform(get("/api/place/search")
                        .param("name", "青秀山")
                        .header("Authorization", "Bearer " + token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].name").value("青秀山风景区"))
                .andExpect(jsonPath("$.data.records[0].city").value("南宁"))
                .andExpect(jsonPath("$.data.records[0].tags").isArray())
                .andExpect(jsonPath("$.data.records[0].tags[0]").value("自然风光"))
                .andExpect(jsonPath("$.data.records[0].lng").exists());
    }

    @Test
    @Order(3)
    void searchByCity() throws Exception {
        mockMvc.perform(get("/api/place/search")
                        .param("city", "南宁")
                        .header("Authorization", "Bearer " + token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(5));
    }

    @Test
    @Order(4)
    void searchByType() throws Exception {
        mockMvc.perform(get("/api/place/search")
                        .param("placeType", "spot")
                        .header("Authorization", "Bearer " + token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(23));
    }

    @Test
    @Order(5)
    void searchCombinedAndPaged() throws Exception {
        // 组合：city=南宁 + placeType=spot → 仅青秀山（1 条）
        mockMvc.perform(get("/api/place/search")
                        .param("city", "南宁")
                        .param("placeType", "spot")
                        .header("Authorization", "Bearer " + token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].name").value("青秀山风景区"));

        // 分页：pageSize=10 → 返回 10 条，total=30
        mockMvc.perform(get("/api/place/search")
                        .param("pageNum", "1")
                        .param("pageSize", "10")
                        .header("Authorization", "Bearer " + token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(30))
                .andExpect(jsonPath("$.data.records.length()").value(10));
    }

    @Test
    @Order(6)
    void searchUnauthorized() throws Exception {
        mockMvc.perform(get("/api/place/search"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401));
    }
}
