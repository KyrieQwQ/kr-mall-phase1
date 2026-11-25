package com.kr.mall.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * SKU 视图。
 * <p>
 * specValueIds 与 SpecGroupView 里的值 ID 对齐，前端据此构建规格矩阵；
 * specText 直接用于展示，避免前端再拼一次。
 */
public record SkuView(
        Long id,
        List<Long> specValueIds,
        String specText,
        BigDecimal price,
        Integer stock,
        String imageUrl,
        Boolean active
) {
}
