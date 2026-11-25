package com.kr.mall.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 口令编码器配置。
 * <p>
 * 只引入 spring-security-crypto 的 BCrypt 实现，不启用 Spring Security 过滤器链，
 * 现有 JwtInterceptor / AdminInterceptor / MerchantInterceptor 鉴权模型保持不变。
 */
@Configuration
public class PasswordConfig {

    /** BCrypt 强度轮数：12 轮约 200~300ms/次，兼顾抗暴力破解与登录响应时间 */
    private static final int BCRYPT_STRENGTH = 12;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(BCRYPT_STRENGTH);
    }
}
