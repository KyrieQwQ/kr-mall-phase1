package com.kr.mall.dto;

import com.kr.mall.entity.Refund;

/**
 * 订单上的售后摘要，避免订单列表为每条订单单独请求退款详情。
 */
public record RefundBrief(
        Long id,
        String type,
        String status,
        String reason,
        String trackingNo,
        String handleNote
) {

    public static RefundBrief from(Refund refund) {
        if (refund == null) {
            return null;
        }
        return new RefundBrief(
                refund.getId(),
                refund.getType(),
                refund.getStatus(),
                refund.getReason(),
                refund.getTrackingNo(),
                refund.getHandleNote());
    }
}
