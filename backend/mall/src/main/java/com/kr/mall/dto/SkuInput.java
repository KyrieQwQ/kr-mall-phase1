package com.kr.mall.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * SKU 入参：一组规格值 + 独立的售价与库存。
 * <p>
 * {@code specValues} 与请求里 {@code specs} 的顺序一一对应，
 * 服务端按该顺序解析出规格值 ID 并生成唯一键，顺序错了组合就对不上，因此必须校验长度一致。
 */
public record SkuInput(
        @NotEmpty(message = "SKU 必须指定规格值")
        List<String> specValues,

        @NotNull(message = "SKU 价格不能为空")
        @DecimalMin(value = "0.01", message = "SKU 价格必须大于 0")
        @Digits(integer = 8, fraction = 2, message = "SKU 价格最多 8 位整数、2 位小数")
        BigDecimal price,

        @NotNull(message = "SKU 库存不能为空")
        @Min(value = 0, message = "SKU 库存不能为负数")
        Integer stock,

        @Size(max = 500, message = "图片地址不能超过 500 个字符")
        String imageUrl,

        /** 为空时默认可售 */
        Boolean active
) {
}
