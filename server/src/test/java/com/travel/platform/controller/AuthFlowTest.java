package com.travel.platform.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 账号体系集成测试（HTTP 层，含 @Valid 强度校验与 JWT 拦截器）。
 * 覆盖 T1.3 验收 V2~V5：验证码找回、错误验证码拦截、修改密码、密码强度三处拦截。
 * 使用随机手机号避免与库内数据冲突；统一响应体约定：业务码在 body.code，HTTP 恒 200。
 */
@SpringBootTest
@AutoConfigureMockMvc
public class AuthFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    public void testRegisterStrengthValidation() throws Exception {
        String phone = randomPhone();
        // V5：纯数字、纯字母、<8 位 三种弱密码均被强度校验拦截（body.code=400）
        assertRegisterFail(phone, "12345678");
        assertRegisterFail(phone, "abcdefgh");
        assertRegisterFail(phone, "abc123");
    }

    @Test
    public void testForgotAndChangePasswordFlow() throws Exception {
        String phone = randomPhone();

        // 1. 注册
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json("phone", phone, "password", "OldPass123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 2. 发验证码
        MvcResult sms = mockMvc.perform(post("/api/auth/sms/code").contentType(MediaType.APPLICATION_JSON)
                        .content(json("phone", phone)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode smsNode = objectMapper.readTree(sms.getResponse().getContentAsString());
        String code = smsNode.get("data").asText();

        // 3. 错误验证码找回 -> 失败（V3）
        mockMvc.perform(post("/api/auth/password/forgot").contentType(MediaType.APPLICATION_JSON)
                        .content(json("phone", phone, "code", "000000", "newPassword", "NewPass456")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));

        // 4. 正确验证码找回 -> 成功（V2）
        mockMvc.perform(post("/api/auth/password/forgot").contentType(MediaType.APPLICATION_JSON)
                        .content(json("phone", phone, "code", code, "newPassword", "NewPass456")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 5. 新密码登录 -> 成功
        MvcResult login = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json("phone", phone, "password", "NewPass456")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode loginNode = objectMapper.readTree(login.getResponse().getContentAsString());
        String token = loginNode.get("data").get("token").asText();

        // 6. 修改密码（V4）
        mockMvc.perform(put("/api/user/password").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("oldPassword", "NewPass456", "newPassword", "ThirdPass789")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 7. 旧密码登录 -> 失败
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json("phone", phone, "password", "NewPass456")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));

        // 8. 新密码登录 -> 成功
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json("phone", phone, "password", "ThirdPass789")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    private void assertRegisterFail(String phone, String password) throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json("phone", phone, "password", password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    /** 随机 11 位手机号，规避库内已有数据冲突 */
    private String randomPhone() {
        long suffix = System.currentTimeMillis() % 100000000L;
        return "137" + String.format("%08d", suffix);
    }

    /** 简易 JSON 构造（键值对，value 均为简单字符串，无转义需求） */
    private String json(String... kv) {
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < kv.length; i += 2) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append('"').append(kv[i]).append("\":\"").append(kv[i + 1]).append('"');
        }
        sb.append('}');
        return sb.toString();
    }
}
