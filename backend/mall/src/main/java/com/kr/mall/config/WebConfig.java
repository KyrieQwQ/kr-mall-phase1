package com.kr.mall.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web 全局配置：跨域规则 + 拦截器注册。
 * <p>
 * 拦截器：
 * <ul>
 *     <li>JwtInterceptor       -> 保护购物车、订单、用户私有动作（地址 / 领券 / 发评价）</li>
 *     <li>AdminInterceptor    -> 保护 /api/admin/**（平台管理员）</li>
 *     <li>MerchantInterceptor  -> 保护 /api/merchant/**（已绑定店铺的商家；管理员后台走 /api/admin）</li>
 * </ul>
 * <p>
 * 公开接口仅限：登录、注册、商品浏览（商品列表/详情、分类、商品评价列表）。
 * 拦截器按受保护前缀正向注册（未注册的路径即公开），因此无需 excludePathPatterns；
 * 公开的评价列表位于受保护前缀内，由 JwtInterceptor 按 GET 方法放行。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final JwtInterceptor jwtInterceptor;
    private final AdminInterceptor adminInterceptor;
    private final MerchantInterceptor merchantInterceptor;

    /**
     * 允许的跨域来源白名单，来自 app.cors.allowed-origins（环境变量 CORS_ALLOWED_ORIGINS）。
     * 不再使用通配符：allowCredentials(true) 下严禁 "*"。
     */
    private final String[] allowedOrigins;

    public WebConfig(JwtInterceptor jwtInterceptor,
                     AdminInterceptor adminInterceptor,
                     MerchantInterceptor merchantInterceptor,
                     @Value("${app.cors.allowed-origins:http://localhost:5173}") String[] allowedOrigins) {
        this.jwtInterceptor = jwtInterceptor;
        this.adminInterceptor = adminInterceptor;
        this.merchantInterceptor = merchantInterceptor;
        this.allowedOrigins = allowedOrigins;
    }

    /**
     * 跨域配置：只放行配置中列出的来源，方法/请求头限定额定值。
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(allowedOrigins)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("Authorization", "Content-Type", "Accept", "X-Request-Id")
                .exposedHeaders("X-Request-Id")
                .allowCredentials(true)
                .maxAge(3600);
    }

    /** 注册拦截器，按路径分配鉴权策略 */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 普通登录：购物车、订单、用户私有动作（地址/领券/发评价）必须登录；
        // 登出也需要 token，用来确定要吊销哪个账号
        registry.addInterceptor(jwtInterceptor)
                .addPathPatterns("/api/cart/**", "/api/orders/**", "/api/user-actions/**",
                        "/api/auth/logout", "/api/auth/me");

        // 平台管理员：后台接口必须是 ADMIN 角色
        registry.addInterceptor(adminInterceptor)
                .addPathPatterns("/api/admin/**");

        // 商家自治：商家后台必须是已绑定店铺的 MERCHANT 角色
        registry.addInterceptor(merchantInterceptor)
                .addPathPatterns("/api/merchant/**");
    }
}
