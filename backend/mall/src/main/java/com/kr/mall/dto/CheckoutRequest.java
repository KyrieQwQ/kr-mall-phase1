package com.kr.mall.dto;

import jakarta.validation.constraints.NotNull;

/** 结算请求：地址必填，优惠券可选。 */
public record CheckoutRequest(
        @NotNull(message = "请选择收货地址")
        Long addressId,

        Long userCouponId
) {
}
