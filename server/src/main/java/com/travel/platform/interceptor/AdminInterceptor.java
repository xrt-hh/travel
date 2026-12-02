package com.travel.platform.interceptor;

import com.travel.platform.common.BusinessException;
import com.travel.platform.common.ResultCode;
import com.travel.platform.common.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 管理员权限拦截器。依赖 JwtInterceptor 先解析 token 写入 UserContext，
 * 本拦截器仅校验角色是否为 admin，否则 403。
 * 注册于 /admin/**（/admin/login 除外），在 JwtInterceptor 之后执行。
 */
@Component
public class AdminInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        if (!"admin".equals(UserContext.getRole())) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        return true;
    }
}
