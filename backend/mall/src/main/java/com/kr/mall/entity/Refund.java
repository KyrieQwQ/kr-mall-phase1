package com.kr.mall.entity;

import com.kr.mall.common.Constants;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * 退款申请：对应数据库表 refunds。
 * <p>
 * 只支持未发货的已支付订单。订单状态与退款记录分离：
 * 订单状态（REFUNDING / REFUNDED）是业务可见状态，退款记录保留原因与处理备注。
 */
@Entity
@Table(name = "refunds", indexes = {
        @Index(name = "idx_refunds_order", columnList = "order_id"),
        @Index(name = "idx_refunds_shop_status_created", columnList = "shop_id,status,created_at")
})
public class Refund {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long orderId;

    @Column(nullable = false)
    private Long userId;

    /** 订单所属店铺，商家审核时用于数据隔离 */
    @Column(nullable = false)
    private Long shopId;

    @Column(length = 500)
    private String reason;

    /** REFUND：未发货仅退款；RETURN：已发货/已完成退货退款 */
    @Column(length = 20, nullable = false)
    private String type = Constants.REFUND_TYPE_REFUND;

    /** 申请前的订单状态，退货被拒绝时恢复；仅退款场景为 PAID */
    @Column(length = 20)
    private String originStatus;

    /** 买家寄回商品的物流单号（退货场景） */
    @Column(length = 64)
    private String trackingNo;

    /** PENDING / APPROVED / SHIPPED / REFUNDED / REJECTED */
    @Column(length = 20, nullable = false)
    private String status = Constants.REFUND_STATUS_PENDING;

    private LocalDateTime createdAt = LocalDateTime.now();

    private LocalDateTime handledAt;

    @Column(length = 500)
    private String handleNote;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getShopId() { return shopId; }
    public void setShopId(Long shopId) { this.shopId = shopId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getOriginStatus() { return originStatus; }
    public void setOriginStatus(String originStatus) { this.originStatus = originStatus; }
    public String getTrackingNo() { return trackingNo; }
    public void setTrackingNo(String trackingNo) { this.trackingNo = trackingNo; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getHandledAt() { return handledAt; }
    public void setHandledAt(LocalDateTime handledAt) { this.handledAt = handledAt; }
    public String getHandleNote() { return handleNote; }
    public void setHandleNote(String handleNote) { this.handleNote = handleNote; }
}
