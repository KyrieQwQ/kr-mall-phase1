package com.kr.mall.common;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 从请求属性中读取当前登录身份。
 * <p>
 * userId / shopId 只由拦截器反查数据库后写入，Controller 不接收任何前端传入的用户身份。
 * 用统一入口取值，避免直接强转导致「属性缺失 -> ClassCastException -> 500」。
 */
public final class AuthContext {

    public static final String USER_ID = "userId";
    public static final String SHOP_ID = "shopId";

    private AuthContext() {
    }

    public static Long userId(HttpServletRequest request) {
        Object value = request.getAttribute(USER_ID);
        if (value instanceof Long id) {
            return id;
        }
        throw new BusinessException(401, "请先登录");
    }

    public static Long shopId(HttpServletRequest request) {
        Object value = request.getAttribute(SHOP_ID);
        if (value instanceof Long id) {
            return id;
        }
        throw new BusinessException(403, "当前账号未绑定店铺，无法使用商家功能");
    }
}
