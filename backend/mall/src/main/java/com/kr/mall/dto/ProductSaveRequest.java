package com.kr.mall.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 商品新增/修改请求。
 * <p>
 * 价格与库存不再挂在商品上：商品只有规格与 SKU 的组合，真实价格与库存在每个 SKU 里。
 * shopId 由服务端按登录身份注入，id 由路径参数决定，均不接受前端传值。
 */
public record ProductSaveRequest(
        @NotBlank(message = "商品名称不能为空")
        @Size(max = 100, message = "商品名称不能超过 100 个字符")
        String name,

        @Size(max = 100, message = "卖点不能超过 100 个字符")
        String subTitle,

        @Size(max = 500, message = "商品描述不能超过 500 个字符")
        String description,

        @Size(max = 500, message = "图片地址不能超过 500 个字符")
        String imageUrl,

        Long brandId,

        Long categoryId,

        /** 为空时：新增默认上架，修改保持原状态 */
        Boolean active,

        @Valid
        List<ParamInput> params,

        @Valid
        @NotEmpty(message = "商品至少要有一个规格组")
        List<SpecGroupInput> specs,

        @Valid
        @NotEmpty(message = "商品至少要有一个 SKU")
        List<SkuInput> skus
) {
}
