package com.kr.mall.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 收货地址实体：对应数据库表 addresses。
 * 一个用户可保存多条地址，其中一条可设为默认地址。
 */
@Entity
@Table(name = "addresses")
public class Address {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 所属用户 ID */
    private Long userId;

    /** 收货人姓名 */
    @Column(length = 50)
    private String receiver;

    /** 收货人手机号 */
    @Column(length = 20)
    private String phone;

    /** 详细收货地址 */
    @Column(length = 500)
    private String detail;

    /** 是否默认地址 */
    private Boolean isDefault = false;

    /** 创建时间 */
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getReceiver() { return receiver; }
    public void setReceiver(String receiver) { this.receiver = receiver; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getDetail() { return detail; }
    public void setDetail(String detail) { this.detail = detail; }
    public Boolean getIsDefault() { return isDefault; }
    public void setIsDefault(Boolean isDefault) { this.isDefault = isDefault; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
