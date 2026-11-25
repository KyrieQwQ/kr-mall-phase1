package com.kr.mall.entity;

import com.kr.mall.common.Constants;
import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 用户领券记录：对应数据库表 user_coupons。
 * 记录某用户领取了哪张券、当前状态和过期时间。
 */
@Entity
@Table(name = "user_coupons",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_user_coupons_user_coupon", columnNames = {"user_id", "coupon_id"}),
        indexes = @Index(name = "idx_user_coupons_user_status", columnList = "user_id,status"))
public class UserCoupon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 所属用户 ID */
    private Long userId;

    /** 关联的优惠券模板 ID */
    private Long couponId;

    /** 状态：UNUSED 未使用 / USED 已使用 */
    private String status = Constants.COUPON_STATUS_UNUSED;

    /** 过期时间：默认领取后 30 天 */
    private LocalDateTime expireTime = LocalDateTime.now().plusDays(Constants.COUPON_VALID_DAYS);

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getCouponId() { return couponId; }
    public void setCouponId(Long couponId) { this.couponId = couponId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getExpireTime() { return expireTime; }
    public void setExpireTime(LocalDateTime expireTime) { this.expireTime = expireTime; }
}
