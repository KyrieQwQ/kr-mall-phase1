package com.kr.mall.entity;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kr.mall.common.Constants;
import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 用户实体：对应数据库表 users。
 * role 字段区分：USER 普通用户 / ADMIN 平台管理员 / MERCHANT 商家。
 * 商家账号通过 shopId 关联所属店铺。
 * <p>
 * password 只做反序列化（写入），任何接口都不会把它序列化返回。
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 登录用户名，唯一 */
    @Column(nullable = false, unique = true, length = 50)
    private String username;

    /** 密码：BCrypt 哈希（$2a$ 前缀，60 字符）；历史明文数据在登录成功时惰性迁移 */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Column(nullable = false, length = 100)
    private String password;

    /** 展示昵称，默认"KR爱好者" */
    @Column(length = 50)
    private String nickname = "KR爱好者";

    /** 头像 URL */
    @Column(length = 200)
    private String avatar;

    /** 角色：USER / ADMIN / MERCHANT */
    @Column(length = 20)
    private String role = Constants.ROLE_USER;

    /** 商家关联的店铺 ID（仅 MERCHANT 角色有值） */
    private Long shopId;

    /**
     * 账号状态：ACTIVE 正常 / BANNED 封禁。
     * 封禁后登录接口会拦截并提示。
     */
    @Column(length = 20)
    private String status = Constants.USER_STATUS_ACTIVE;

    /** 注册时间 */
    private LocalDateTime createdAt = LocalDateTime.now();

    /**
     * 令牌版本：每次登出 +1，JWT 中携带签发时的版本。
     * 拦截器比对不一致即视为已登出，实现服务端吊销（无需 Redis 黑名单）。
     * 历史 Token 没有 ver claim，按 0 处理，与列默认值一致。
     */
    @Column(nullable = false, columnDefinition = "bigint default 0")
    private Long tokenVersion = 0L;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public String getAvatar() { return avatar; }
    public void setAvatar(String avatar) { this.avatar = avatar; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public Long getShopId() { return shopId; }
    public void setShopId(Long shopId) { this.shopId = shopId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getTokenVersion() { return tokenVersion; }
    public void setTokenVersion(Long tokenVersion) { this.tokenVersion = tokenVersion; }
}
