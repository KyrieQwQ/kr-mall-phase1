package com.kr.mall.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商品参数对比：列是被对比的商品，行是参数。
 * <p>
 * 参数名取所有被对比商品参数名的并集，缺参数的商品在对应单元格给 null，
 * 前端渲染成「—」，这样不同商品的参数表也能对齐比较。
 */
public record CompareView(
        List<Column> columns,
        List<Row> rows
) {

    /** 一列：一个商品 */
    public record Column(
            Long productId,
            String name,
            String imageUrl,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            String brandName
    ) {
    }

    /** 一行：一个参数名 + 各商品的值，顺序与 columns 一致 */
    public record Row(String name, List<String> values) {
    }
}
