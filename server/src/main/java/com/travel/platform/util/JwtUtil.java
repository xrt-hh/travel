package com.travel.platform.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 工具类。基于 jjwt 0.12.x。
 * secret 与有效期通过环境变量占位注入，默认值仅用于本地开发。
 */
@Component
public class JwtUtil {

    @Value("${jwt.secret:travel-bishe-default-secret-key-for-jwt-hs256-0123456789}")
    private String secret;

    @Value("${jwt.expire-days:7}")
    private long expireDays;

    private SecretKey getKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 生成 token。
     *
     * @param userId 用户标识
     * @param role   全局角色（admin / user）
     */
    public String generateToken(Long userId, String role) {
        Date now = new Date();
        Date expire = new Date(now.getTime() + expireDays * 24L * 3600L * 1000L);
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("role", role)
                .issuedAt(now)
                .expiration(expire)
                .signWith(getKey())
                .compact();
    }

    /**
     * 解析 token，返回声明。解析失败抛出异常由调用方处理。
     */
    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(getKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
