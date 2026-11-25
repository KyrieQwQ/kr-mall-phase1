package com.kr.mall.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 商品参数入参：参数不影响购买，只用于详情页参数表与商品对比。
 */
public record ParamInput(
        @NotBlank(message = "参数名不能为空")
        @Size(max = 50, message = "参数名不能超过 50 个字符")
        String name,

        @NotBlank(message = "参数值不能为空")
        @Size(max = 255, message = "参数值不能超过 255 个字符")
        String value,

        /** 是否参与商品对比，为空时视为参与 */
        Boolean comparable
) {
}
