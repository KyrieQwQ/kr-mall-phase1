package com.kr.mall.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * 站内通知：对应数据库表 notifications。
 * <p>
 * 用于把店铺审核、售后审核等结果推给相关用户，避免只能靠刷新页面发现状态变化。
 */
@Entity
@Table(name = "notifications", indexes = {
        @Index(name = "idx_notifications_user_created", columnList = "user_id,created_at"),
        @Index(name = "idx_notifications_user_read", columnList = "user_id,read_flag")
})
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    /** 事件类型，如 SHOP_APPROVED / REFUND_REQUESTED */
    @Column(length = 40, nullable = false)
    private String type;

    @Column(length = 100, nullable = false)
    private String title;

    @Column(length = 500)
    private String content;

    /** 点击通知后跳转的前端路径 */
    @Column(length = 255)
    private String link;

    @Column(name = "read_flag", nullable = false)
    private Boolean readFlag = false;

    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getLink() { return link; }
    public void setLink(String link) { this.link = link; }
    public Boolean getReadFlag() { return readFlag; }
    public void setReadFlag(Boolean readFlag) { this.readFlag = readFlag; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
