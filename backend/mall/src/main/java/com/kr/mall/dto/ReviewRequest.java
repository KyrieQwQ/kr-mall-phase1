package com.kr.mall.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 发表商品评价请求。 */
public record ReviewRequest(
        @NotNull(message = "商品 ID 不能为空")
        Long productId,

        @NotNull(message = "请选择评分")
        @Min(value = 1, message = "评分最低 1 星")
        @Max(value = 5, message = "评分最高 5 星")
        Integer rating,

        @NotBlank(message = "评价内容不能为空")
        @Size(max = 500, message = "评价内容不能超过 500 个字符")
        String content,

        /** 必填：只允许评价本人已支付的订单 */
        @NotNull(message = "请选择要评价的订单")
        Long orderId
) {
}
