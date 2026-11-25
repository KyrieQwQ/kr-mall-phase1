package com.kr.mall.dto;

import com.kr.mall.common.Constants;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** 修改购物车数量请求。 */
public record QuantityRequest(
        @NotNull(message = "数量不能为空")
        @Min(value = 1, message = "购买数量必须大于 0")
        @Max(value = Constants.MAX_CART_QUANTITY, message = "单个商品购买数量不能超过 {value}")
        Integer quantity
) {
}
