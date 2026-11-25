package com.kr.mall.dto;

import com.kr.mall.entity.OrderItem;

import java.math.BigDecimal;

/** 订单明细视图（商品名称/图片/价格均为下单时的快照）。 */
public record OrderItemView(
        Long id,
        Long productId,
        Long skuId,
        String skuSpecText,
        String productName,
        String productImage,
        Integer quantity,
        BigDecimal price
) {

    public static OrderItemView from(OrderItem item) {
        return new OrderItemView(item.getId(), item.getProductId(), item.getSkuId(),
                item.getSkuSpecText(), item.getProductName(), item.getProductImage(),
                item.getQuantity(), item.getPrice());
    }
}
