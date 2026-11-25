package com.kr.mall.dto;

import java.math.BigDecimal;

/**
 * 购物车条目视图：条目 + 商品与规格快照。
 * <p>
 * 一次查询返回，前端不再为每条明细请求商品详情；
 * 价格与库存取 SKU 的值，商品级的 min/max/total 只是聚合展示。
 */
public record CartItemView(
        Long id,
        Long skuId,
        Long productId,
        String specText,
        Integer quantity,
        BigDecimal price,
        Integer stock,
        String name,
        String imageUrl,
        Boolean active,
        Boolean available,
        Long shopId,
        String shopName
) {
}
