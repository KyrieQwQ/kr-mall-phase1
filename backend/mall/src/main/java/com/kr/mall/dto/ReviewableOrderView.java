package com.kr.mall.dto;

import java.time.LocalDateTime;

/**
 * 可评价订单视图：用户已支付且尚未评价的订单。
 * <p>
 * 商品名取订单明细快照，商品改名后历史订单仍显示下单时的名称。
 */
public record ReviewableOrderView(
        Long orderId,
        LocalDateTime createdAt,
        String productName
) {
}
