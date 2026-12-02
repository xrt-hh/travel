package com.travel.platform.controller;

import com.travel.platform.common.Result;
import com.travel.platform.common.UserContext;
import com.travel.platform.mapper.UserMapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 健康检查接口（P0 联通自检用，非业务功能）。
 * /api/ping        —— 无需登录，验证后端 + 数据库连通
 * /api/ping/auth   —— 需携带 token，验证 JWT 拦截器
 */
@RestController
@RequestMapping("/api")
public class HealthController {

    private final UserMapper userMapper;

    public HealthController(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @GetMapping("/ping")
    public Result<Map<String, Object>> ping() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", "up");
        data.put("serverTime", LocalDateTime.now().toString());
        Long userCount = userMapper.selectCount(null);
        data.put("db", "connected");
        data.put("userCount", userCount);
        return Result.success(data);
    }

    @GetMapping("/ping/auth")
    public Result<Map<String, Object>> authPing() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("userId", UserContext.getUserId());
        data.put("role", UserContext.getRole());
        return Result.success(data);
    }
}
