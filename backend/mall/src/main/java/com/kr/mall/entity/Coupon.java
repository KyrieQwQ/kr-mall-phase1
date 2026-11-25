package com.kr.mall.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

/**
 * 优惠券模板实体：对应数据库表 coupons。
 * 一张优惠券有面值、使用门槛、发行量和剩余量。
 */
@Entity
@Table(name = "coupons")
public class Coupon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 优惠券名称 */
    private String name;

    /** 使用门槛：满多少金额可用 */
    private BigDecimal minAmount;

    /** 优惠金额：满足门槛后减多少 */
    private BigDecimal discountAmount;

    /** 总发行量 */
    private Integer totalCount;

    /** 剩余可领数量 */
    private Integer remainCount;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public BigDecimal getMinAmount() { return minAmount; }
    public void setMinAmount(BigDecimal minAmount) { this.minAmount = minAmount; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }
    public Integer getTotalCount() { return totalCount; }
    public void setTotalCount(Integer totalCount) { this.totalCount = totalCount; }
    public Integer getRemainCount() { return remainCount; }
    public void setRemainCount(Integer remainCount) { this.remainCount = remainCount; }
}
