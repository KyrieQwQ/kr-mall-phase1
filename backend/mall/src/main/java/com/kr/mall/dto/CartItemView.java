package com.kr.mall.dto;

/** 购物车条目视图：条目 + 商品快照，一次查询返回，避免前端 N+1。 */
public record CartItemView(
        Long id,
        Long productId,
        Integer quantity,
        ProductSnapshot product
) {
}
