package com.kr.mall.config;

import com.kr.mall.common.Constants;
import com.kr.mall.entity.User;
import com.kr.mall.repository.UserRepository;
import com.kr.mall.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

/**
 * 三个拦截器共用的鉴权机械步骤：预检判断、Bearer 解析、反查用户、账号状态判断。
 * <p>
 * 只抽机械步骤，角色判断与失败语义（401 / 403 及文案）仍留在各拦截器，
 * 避免统一成基类后抹平 Jwt / Admin / Merchant 三套不同的拒绝规则。
 */
@Component
public class JwtAuthSupport {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;

    public JwtAuthSupport(JwtUtil jwtUtil, UserRepository userRepository) {
        this.jwtUtil = jwtUtil;
        this.userRepository = userRepository;
    }

    /** CORS 预检请求不做鉴权 */
    public static boolean isPreflight(HttpServletRequest request) {
        return "OPTIONS".equalsIgnoreCase(request.getMethod());
    }

    /**
     * 解析 Authorization: Bearer &lt;token&gt; 得到 userId 与令牌版本。
     * 没有请求头、token 非法或已过期都返回 null，由调用方决定回 401 还是 403。
     */
    public JwtUtil.TokenPayload parseToken(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith(BEARER_PREFIX)) {
            return null;
        }
        try {
            return jwtUtil.parse(auth.substring(BEARER_PREFIX.length()));
        } catch (Exception ex) {
            return null;
        }
    }

    /** 解析 userId；调用方不关心令牌版本时使用 */
    public Long parseUserId(HttpServletRequest request) {
        JwtUtil.TokenPayload payload = parseToken(request);
        return payload == null ? null : payload.userId();
    }

    /**
     * 令牌版本是否仍然有效。
     * 用户登出后 tokenVersion 自增，旧 Token 的 ver 不再匹配，即被吊销。
     */
    public static boolean versionMatches(User user, JwtUtil.TokenPayload payload) {
        if (user == null || payload == null) {
            return false;
        }
        long current = user.getTokenVersion() == null ? 0L : user.getTokenVersion();
        return current == payload.version();
    }

    /** 反查用户：token 有效不代表账号仍可用（可能已删除） */
    public User loadUser(Long userId) {
        return userId == null ? null : userRepository.findById(userId).orElse(null);
    }

    /** 历史数据里 status 可能为 NULL（早期 data.sql 未写该列），按正常处理 */
    public static boolean isActive(User user) {
        return user.getStatus() == null || Constants.USER_STATUS_ACTIVE.equals(user.getStatus());
    }
}
