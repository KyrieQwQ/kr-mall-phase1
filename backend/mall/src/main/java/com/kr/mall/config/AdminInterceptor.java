package com.kr.mall.config;

import com.kr.mall.common.AuthContext;
import com.kr.mall.common.Constants;
import com.kr.mall.entity.User;
import com.kr.mall.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 管理员权限拦截器。
 * <p>
 * 拦截 /api/admin/** 下的所有接口，除了要登录外，
 * 还要根据 userId 反查数据库，确认用户角色为 ADMIN 才放行。
 * 角色判断放数据库而不是 Token 里，避免用户被降级后 Token 仍有效。
 */
@Component
public class AdminInterceptor implements HandlerInterceptor {

    private final JwtAuthSupport authSupport;

    public AdminInterceptor(JwtAuthSupport authSupport) {
        this.authSupport = authSupport;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // CORS 预检请求直接放行
        if (JwtAuthSupport.isPreflight(request)) {
            return true;
        }

        JwtUtil.TokenPayload payload = authSupport.parseToken(request);
        User user = payload == null ? null : authSupport.loadUser(payload.userId());
        // 必须存在、令牌版本有效、角色为 ADMIN 且账号未被封禁，才放行
        // （status 为 NULL 视为正常：兼容早期未写该列的历史数据）
        if (user != null
                && JwtAuthSupport.versionMatches(user, payload)
                && Constants.ROLE_ADMIN.equals(user.getRole())
                && JwtAuthSupport.isActive(user)) {
            request.setAttribute(AuthContext.USER_ID, payload.userId());
            return true;
        }
        return ApiErrorWriter.write(response, 403, "无权访问，需要管理员权限");
    }
}
