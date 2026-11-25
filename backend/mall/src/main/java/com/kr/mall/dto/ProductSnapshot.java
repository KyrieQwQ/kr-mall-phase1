package com.kr.mall.dto;

import java.math.BigDecimal;

/**
 * 购物车里的商品快照。
 * <p>
 * 购物车接口一次性返回商品信息，前端不再对每条明细发一次 /products/{id} 请求，
 * 把「1 + N 次 HTTP」降为 1 次。
 */
public record ProductSnapshot(
        Long id,
        String name,
        BigDecimal price,
        Integer stock,
        String imageUrl,
        Boolean active,
        Long shopId,
        Boolean available,
        String shopName
) {
}
