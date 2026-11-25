package com.kr.mall.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 品牌实体：对应表 brands。
 * <p>
 * 品牌是筛选与品牌馆的入口。一期只有自营商品，品牌由平台后台维护；
 * status=ACTIVE 的品牌才对买家端可见。
 */
@Entity
@Table(name = "brands", uniqueConstraints = {
        @UniqueConstraint(name = "uk_brands_name", columnNames = "name")
})
public class Brand {

    /** 品牌对买家端可见 */
    public static final String STATUS_ACTIVE = "ACTIVE";
    /** 品牌已停用，不再出现在筛选与品牌馆 */
    public static final String STATUS_INACTIVE = "INACTIVE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 品牌名，全局唯一 */
    @Column(nullable = false, length = 50)
    private String name;

    /** 品牌 logo 图片 URL */
    @Column(length = 500)
    private String logo;

    /** 品牌简介，品牌馆头部展示 */
    @Column(length = 500)
    private String description;

    /** 排序值，越小越靠前 */
    @Column(nullable = false)
    private Integer sort = 0;

    /** 状态：ACTIVE / INACTIVE */
    @Column(nullable = false, length = 20)
    private String status = STATUS_ACTIVE;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getLogo() { return logo; }
    public void setLogo(String logo) { this.logo = logo; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
