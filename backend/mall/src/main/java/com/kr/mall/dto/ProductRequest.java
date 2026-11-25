package com.kr.mall.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * 商品新增/修改请求。
 * <p>
 * 只允许写入这些字段：shopId 由服务端根据登录身份注入，id 由路径参数决定。
 * 旧实现直接把前端 JSON 绑到 Product 实体上，客户端可以顺带改 shopId 等仅应由服务端注入的字段，
 * 属于典型的批量赋值（mass assignment）风险。
 */
public record ProductRequest(
        @NotBlank(message = "商品名称不能为空")
        @Size(max = 100, message = "商品名称不能超过 100 个字符")
        String name,

        @Size(max = 500, message = "商品描述不能超过 500 个字符")
        String description,

        @NotNull(message = "商品价格不能为空")
        @DecimalMin(value = "0.01", message = "商品价格必须大于 0")
        @Digits(integer = 8, fraction = 2, message = "商品价格最多 8 位整数、2 位小数")
        BigDecimal price,

        @NotNull(message = "库存不能为空")
        @Min(value = 0, message = "库存不能为负数")
        Integer stock,

        @Size(max = 500, message = "图片地址不能超过 500 个字符")
        String imageUrl,

        Long categoryId,

        /** 为空时：新增默认上架，修改保持原状态 */
        Boolean active
) {
}
