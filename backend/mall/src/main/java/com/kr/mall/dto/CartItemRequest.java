package com.kr.mall.dto;

import com.kr.mall.common.Constants;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** 加入购物车请求：选的是某一个 SKU，商品由 SKU 反查得到。 */
public record CartItemRequest(
        @NotNull(message = "SKU ID 不能为空")
        @Positive(message = "SKU ID 不合法")
        Long skuId,

        /** 允许为空，缺省按 1 件处理 */
        @Positive(message = "购买数量必须大于 0")
        @Max(value = Constants.MAX_CART_QUANTITY, message = "单个商品购买数量不能超过 {value}")
        Integer quantity
) {
}
