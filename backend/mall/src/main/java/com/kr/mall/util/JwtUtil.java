package com.kr.mall.util;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 工具类：负责登录令牌的生成与解析。
 * <p>
 * Token 中只存放 userId（subject）和 username（claim），
 * 角色判断通过拦截器根据 userId 反查数据库得到，避免 Token 篡改。
 * <p>
 * 安全约定：
 * <ul>
 *     <li>签名密钥只从配置（环境变量 JWT_SECRET）注入，仓库中不保存任何密钥；</li>
 *     <li>启动时校验密钥长度，不足 HS256 要求的 256 位则直接启动失败（fail-fast），
 *         避免"配置漏了却以为安全"的静默降级；</li>
 *     <li>签名与校验算法固定为 HS256，解析后再次校验 header 算法，防止算法替换。</li>
 * </ul>
 */
@Component
public class JwtUtil {

    /** 固定签名算法；不使用 alg=none，也不接受其他 HS 变体 */
    private static final SignatureAlgorithm ALGORITHM = SignatureAlgorithm.HS256;

    /** HS256 要求密钥至少 256 位（32 字节） */
    private static final int MIN_SECRET_BYTES = 32;

    /** 签名密钥，从 application.yml 的 ${JWT_SECRET} 注入 */
    @Value("${jwt.secret}")
    private String secret;

    /** Token 有效期，单位毫秒，从 ${JWT_EXPIRATION} 注入 */
    @Value("${jwt.expiration}")
    private Long expiration;

    /**
     * 启动自检：密钥缺失或过短时让应用启动失败，而不是带着弱密钥上线。
     * 异常信息只描述配置项，不打印密钥内容。
     */
    @PostConstruct
    void validateConfiguration() {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException(
                    "JWT 密钥未配置：请设置环境变量 JWT_SECRET（至少 32 字节），参考 README 的环境变量清单");
        }
        int length = secret.getBytes(StandardCharsets.UTF_8).length;
        if (length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "JWT 密钥长度不足：当前 " + length + " 字节，HS256 要求至少 " + MIN_SECRET_BYTES
                            + " 字节；请更换 JWT_SECRET");
        }
        if (expiration == null || expiration <= 0) {
            throw new IllegalStateException("jwt.expiration 配置非法：必须为正整数（毫秒）");
        }
    }

    /** 由配置的 secret 生成 HMAC-SHA 密钥 */
    private SecretKey key() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 为登录用户生成 Token。
     *
     * @param userId       用户主键
     * @param username     用户名
     * @param tokenVersion 当前令牌版本；登出后版本自增使旧 Token 失效
     * @return 加密后的 JWT 字符串
     */
    public String generateToken(Long userId, String username, Long tokenVersion) {
        return Jwts.builder()
                .setSubject(String.valueOf(userId))
                .claim("username", username)
                .claim("ver", tokenVersion == null ? 0L : tokenVersion)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(key(), ALGORITHM)
                .compact();
    }

    /** Token 中与鉴权相关的负载 */
    public record TokenPayload(Long userId, long version) {
    }

    /**
     * 解析 Token，取出 userId 与令牌版本。
     *
     * @param token 前端传来的 Bearer Token（不含 "Bearer " 前缀）
     * @throws JwtException Token 无效、过期、签名错误或算法不符时抛出
     */
    public TokenPayload parse(String token) {
        Jws<Claims> jws = Jwts.parserBuilder().setSigningKey(key()).build()
                .parseClaimsJws(token);
        // 显式校验算法，拒绝 HS384/HS512 等变体，避免算法替换类攻击
        if (!ALGORITHM.getValue().equals(jws.getHeader().getAlgorithm())) {
            throw new JwtException("不支持的 JWT 签名算法");
        }
        Claims claims = jws.getBody();
        Object rawVersion = claims.get("ver");
        long version = rawVersion instanceof Number number ? number.longValue() : 0L;
        return new TokenPayload(Long.valueOf(claims.getSubject()), version);
    }

    /** 兼容旧调用：只取 userId */
    public Long parseUserId(String token) {
        return parse(token).userId();
    }
}
