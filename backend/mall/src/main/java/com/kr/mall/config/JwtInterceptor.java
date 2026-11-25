package com.kr.mall.config;

import com.kr.mall.common.AuthContext;
import com.kr.mall.entity.User;
import com.kr.mall.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.regex.Pattern;

/**
 * 普通登录拦截器。
 * <p>
 * 拦截 /api/cart/**、/api/orders/**、/api/user-actions/** 下的请求，
 * 校验请求头 Authorization: Bearer &lt;token&gt; 是否有效。
 * 校验通过后把 userId 写入 request 属性，Controller 只认这个值，不信任前端传入的 userId。
 * <p>
 * 除了验签，还会反查用户：账号被删除或封禁后，旧 token 立即失效，
 * 不必等 2 小时有效期结束。
 * <p>
 * 例外：商品评价**列表**（GET /api/user-actions/reviews/**）属于公开商品浏览能力，未登录也可读。
 * 该判断放在这里而不是 excludePathPatterns，是因为同一前缀下的 POST /api/user-actions/reviews
 * （发评价）必须登录，路径级排除无法区分请求方法。
 */
@Component
public class JwtInterceptor implements HandlerInterceptor {

    /** 公开只读路径：/api/user-actions/reviews/{数字商品ID}；/reviews/orders 属于用户私有，必须登录 */
    private static final Pattern PUBLIC_REVIEW_PATH =
            Pattern.compile("^/api/user-actions/reviews/\\d+$");

    private final JwtAuthSupport authSupport;

    public JwtInterceptor(JwtAuthSupport authSupport) {
        this.authSupport = authSupport;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // CORS 预检请求（OPTIONS）直接放行，不做鉴权
        if (JwtAuthSupport.isPreflight(request)) {
            return true;
        }
        // 公开只读接口：商品评价列表，未登录可访问且不需要 userId
        if (isPublicReviewList(request)) {
            return true;
        }
        // token 缺失或非法：按未登录处理
        JwtUtil.TokenPayload payload = authSupport.parseToken(request);
        if (payload == null) {
            return ApiErrorWriter.write(response, 401, "请先登录");
        }
        User user = authSupport.loadUser(payload.userId());
        if (user == null) {
            return ApiErrorWriter.write(response, 401, "账号不存在，请重新登录");
        }
        if (!JwtAuthSupport.versionMatches(user, payload)) {
            return ApiErrorWriter.write(response, 401, "登录状态已失效，请重新登录");
        }
        if (!JwtAuthSupport.isActive(user)) {
            return ApiErrorWriter.write(response, 401, "该账号已被封禁，请联系平台客服");
        }
        // 把 userId 暂存到 request，供 Controller 读取（唯一的用户身份来源）
        request.setAttribute(AuthContext.USER_ID, payload.userId());
        return true;
    }

    /** 仅方法为 GET 且路径是「评价列表 + 数字商品 ID」时视为公开请求 */
    private boolean isPublicReviewList(HttpServletRequest request) {
        return "GET".equalsIgnoreCase(request.getMethod())
                && PUBLIC_REVIEW_PATH.matcher(request.getServletPath()).matches();
    }
}
