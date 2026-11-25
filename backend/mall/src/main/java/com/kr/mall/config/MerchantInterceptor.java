package com.kr.mall.config;

import com.kr.mall.common.AuthContext;
import com.kr.mall.common.Constants;
import com.kr.mall.entity.Shop;
import com.kr.mall.entity.User;
import com.kr.mall.repository.ShopRepository;
import com.kr.mall.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 商家拦截器：保护 /api/merchant/** 路径。
 * <p>
 * 必须同时满足：
 * <ul>
 *     <li>账号存在且未被封禁；</li>
 *     <li>角色为 MERCHANT；</li>
 *     <li>已绑定店铺（shopId 非空）。</li>
 * </ul>
 * 旧实现允许 ADMIN 访问商家后台，但管理员没有 shopId：
 * 查询会拿到空结果，更危险的是保存店铺时 id 为 null，Hibernate 会插入一条新店铺。
 * 平台管理员应使用 /api/admin/**，不应复用商家接口。
 */
@Component
public class MerchantInterceptor implements HandlerInterceptor {

    private final JwtAuthSupport authSupport;
    private final ShopRepository shopRepository;

    public MerchantInterceptor(JwtAuthSupport authSupport, ShopRepository shopRepository) {
        this.authSupport = authSupport;
        this.shopRepository = shopRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        // CORS 预检请求直接放行，否则跨域下商家后台不可用
        if (JwtAuthSupport.isPreflight(request)) {
            return true;
        }

        JwtUtil.TokenPayload payload = authSupport.parseToken(request);
        User user = payload == null ? null : authSupport.loadUser(payload.userId());
        if (user == null
                || !JwtAuthSupport.versionMatches(user, payload)
                || !JwtAuthSupport.isActive(user)
                || !Constants.ROLE_MERCHANT.equals(user.getRole())
                || user.getShopId() == null) {
            return ApiErrorWriter.write(response, 403, "无权访问，需要已绑定店铺的商家账号");
        }

        // 店铺必须已通过审核且处于营业状态；历史数据 status 为空视为正常
        Shop shop = shopRepository.findById(user.getShopId()).orElse(null);
        if (shop == null) {
            return ApiErrorWriter.write(response, 403, "店铺不存在，请联系平台客服");
        }
        String status = shop.getStatus();
        if (status != null && !Constants.SHOP_STATUS_ACTIVE.equals(status)) {
            return ApiErrorWriter.write(response, 403, shopStatusMessage(status));
        }

        request.setAttribute(AuthContext.USER_ID, payload.userId());
        request.setAttribute(AuthContext.SHOP_ID, user.getShopId());
        return true;
    }

    /** 不同店铺状态给出可操作的提示，避免商家只看到笼统的 403 */
    private String shopStatusMessage(String status) {
        if (Constants.SHOP_STATUS_PENDING.equals(status)) {
            return "店铺正在审核中，请等待平台通过后刷新";
        }
        if (Constants.SHOP_STATUS_REJECTED.equals(status)) {
            return "店铺审核未通过，请联系平台客服";
        }
        if (Constants.SHOP_STATUS_CLOSED.equals(status)) {
            return "店铺已关停，请联系平台客服";
        }
        return "店铺状态异常，请联系平台客服";
    }
}
