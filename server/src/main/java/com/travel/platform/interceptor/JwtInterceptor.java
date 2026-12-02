package com.travel.platform.interceptor;

import com.travel.platform.common.BusinessException;
import com.travel.platform.common.ResultCode;
import com.travel.platform.common.UserContext;
import com.travel.platform.util.JwtUtil;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.regex.Pattern;

/**
 * JWT 认证拦截器。解析 Authorization: Bearer <token>，
 * 将 userId / role 写入用户上下文；失败抛 401 业务异常。
 * 对「游客可读」的 GET 接口支持可选 token：无 token 放行（不设用户上下文），
 * 有 token 则照常解析（便于后续按用户身份个性化）。
 */
@Component
public class JwtInterceptor implements HandlerInterceptor {

    /** 游客可读的招募详情：GET /api/recruit/{数字 id}（探索式未揭晓由服务层脱敏）。 */
    private static final Pattern RECRUIT_DETAIL = Pattern.compile("^/api/recruit/\\d+$");
    /** 游客可读的招募列表：GET /api/recruit/list。 */
    private static final Pattern RECRUIT_LIST = Pattern.compile("^/api/recruit/list$");
    /** 游客可读的主题标签列表：GET /api/tag/list。 */
    private static final Pattern TAG_LIST = Pattern.compile("^/api/tag/list$");

    private final JwtUtil jwtUtil;

    public JwtInterceptor(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // CORS 预检请求直接放行
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String reqPath = path(request);
        boolean publicRead = "GET".equalsIgnoreCase(request.getMethod())
                && (RECRUIT_DETAIL.matcher(reqPath).matches()
                    || RECRUIT_LIST.matcher(reqPath).matches()
                    || TAG_LIST.matcher(reqPath).matches());

        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            if (publicRead) {
                return true; // 游客可读，不设用户上下文
            }
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        String token = authHeader.substring(7);
        try {
            Claims claims = jwtUtil.parseToken(token);
            Long userId = Long.valueOf(claims.getSubject());
            String role = claims.get("role", String.class);
            UserContext.set(userId, role);
            return true;
        } catch (Exception e) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
    }

    /** 去掉 context path 后的请求路径，口径与 WebMvcConfig 的 excludePathPatterns 一致。 */
    private String path(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String ctx = request.getContextPath();
        if (ctx != null && !ctx.isEmpty() && uri.startsWith(ctx)) {
            uri = uri.substring(ctx.length());
        }
        return uri;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }
}
