package com.travel.platform.util;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * JWT 工具单元测试：验证生成 / 解析往返，并打印一个示例 token 供 Postman 联调用。
 */
@SpringBootTest
class JwtUtilTest {

    @Autowired
    private JwtUtil jwtUtil;

    @Test
    void generateAndParseToken() {
        String token = jwtUtil.generateToken(1L, "user");
        assertNotNull(token);

        // 写入文件，避免控制台编码混排导致 token 字符损坏
        try {
            Files.writeString(Path.of("target", "generated-token.txt"), token);
        } catch (Exception ignored) {
            // 写文件失败不影响测试断言
        }

        Claims claims = jwtUtil.parseToken(token);
        assertEquals("1", claims.getSubject());
        assertEquals("user", claims.get("role", String.class));
    }
}
