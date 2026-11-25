package com.kr.mall.dto;

import com.kr.mall.entity.Order;
import com.kr.mall.entity.OrderItem;
import com.kr.mall.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单视图。
 * <p>
 * 不直接序列化 Order 实体，原因：
 * <ul>
 *     <li>Order.items 是懒加载集合，脱离事务后序列化会触发 LazyInitializationException；
 *         即便开启 open-in-view，也会造成 N+1 查询和数据库连接被前端渲染时长占用；</li>
 *     <li>实体字段发生变化会直接改变 API 契约，DTO 是显式的对外合同。</li>
 * </ul>
 */
public record OrderView(
        Long id,
        Long userId,
        Long shopId,
        BigDecimal totalAmount,
        BigDecimal discountAmount,
        OrderStatus status,
        String statusLabel,
        LocalDateTime createdAt,
        String receiverName,
        String receiverPhone,
        String receiverAddress,
        Long userCouponId,
        String checkoutNo,
        List<OrderItemView> items,
        RefundBrief refund
) {

    public static OrderView from(Order order, List<OrderItem> items, RefundBrief refund) {
        OrderStatus status = order.getStatus();
        return new OrderView(
                order.getId(),
                order.getUserId(),
                order.getShopId(),
                order.getTotalAmount(),
                order.getDiscountAmount(),
                status,
                status == null ? null : status.getLabel(),
                order.getCreatedAt(),
                order.getReceiverName(),
                order.getReceiverPhone(),
                order.getReceiverAddress(),
                order.getUserCouponId(),
                order.getCheckoutNo(),
                items == null ? List.of() : items.stream().map(OrderItemView::from).toList(),
                refund
        );
    }
}
