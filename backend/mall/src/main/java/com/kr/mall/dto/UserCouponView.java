package com.kr.mall.dto;

import com.kr.mall.entity.Coupon;
import com.kr.mall.entity.UserCoupon;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 我的优惠券视图：带上模板信息，前端不用二次请求。 */
public record UserCouponView(
        Long id,
        Long couponId,
        String couponName,
        BigDecimal minAmount,
        BigDecimal discountAmount,
        LocalDateTime expireTime,
        String status
) {

    /** 模板可能已被删除：此时模板字段留空，券记录本身仍展示 */
    public static UserCouponView from(UserCoupon userCoupon, Coupon coupon) {
        return new UserCouponView(
                userCoupon.getId(),
                userCoupon.getCouponId(),
                coupon == null ? null : coupon.getName(),
                coupon == null ? null : coupon.getMinAmount(),
                coupon == null ? null : coupon.getDiscountAmount(),
                userCoupon.getExpireTime(),
                userCoupon.getStatus());
    }
}
