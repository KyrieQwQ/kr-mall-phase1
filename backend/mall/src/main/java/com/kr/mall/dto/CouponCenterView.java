package com.kr.mall.dto;

import com.kr.mall.entity.Coupon;

import java.math.BigDecimal;

/**
 * 领券中心视图：在券模板基础上补充当前用户是否已领、是否已抢光。
 * <p>
 * 前端据此直接渲染「已领取 / 已抢光」禁用态，不再靠点击后报错。
 */
public record CouponCenterView(
        Long id,
        String name,
        BigDecimal minAmount,
        BigDecimal discountAmount,
        Integer totalCount,
        Integer remainCount,
        boolean claimed,
        boolean soldOut
) {

    public static CouponCenterView from(Coupon coupon, boolean claimed) {
        boolean soldOut = coupon.getRemainCount() == null || coupon.getRemainCount() <= 0;
        return new CouponCenterView(
                coupon.getId(),
                coupon.getName(),
                coupon.getMinAmount(),
                coupon.getDiscountAmount(),
                coupon.getTotalCount(),
                coupon.getRemainCount(),
                claimed,
                soldOut);
    }
}
