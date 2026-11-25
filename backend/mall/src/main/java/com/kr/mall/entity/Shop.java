package com.kr.mall.entity;

import com.kr.mall.common.Constants;
import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 店铺实体：对应数据库表 shops。
 * B2B2C 多商户模式下，每个店铺归属一个商家账号（User.shopId）。
 */
@Entity
@Table(name = "shops")
public class Shop {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 店铺名称 */
    private String name;

    /** 店铺 Logo URL */
    private String logo;

    /** 店铺公告 / 描述 */
    @Column(length = 500)
    private String description;

    /** 店铺状态：ACTIVE 营业 / CLOSED 关店 */
    private String status = Constants.SHOP_STATUS_ACTIVE;

    /** 开店时间 */
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getLogo() { return logo; }
    public void setLogo(String logo) { this.logo = logo; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
