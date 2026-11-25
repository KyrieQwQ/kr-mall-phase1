package com.kr.mall.dto;

import com.kr.mall.entity.Order;
import com.kr.mall.entity.Refund;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 退款审核视图：退款记录 + 订单金额与收货人，前端列表不用二次查询。
 */
public record RefundView(
        Long id,
        Long orderId,
        Long userId,
        Long shopId,
        String type,
        String originStatus,
        String reason,
        String status,
        String trackingNo,
        LocalDateTime createdAt,
        LocalDateTime handledAt,
        String handleNote,
        BigDecimal orderAmount,
        String receiverName
) {

    public static RefundView from(Refund refund, Order order) {
        return new RefundView(
                refund.getId(),
                refund.getOrderId(),
                refund.getUserId(),
                refund.getShopId(),
                refund.getType(),
                refund.getOriginStatus(),
                refund.getReason(),
                refund.getStatus(),
                refund.getTrackingNo(),
                refund.getCreatedAt(),
                refund.getHandledAt(),
                refund.getHandleNote(),
                order == null ? null : order.getTotalAmount(),
                order == null ? null : order.getReceiverName());
    }
}
