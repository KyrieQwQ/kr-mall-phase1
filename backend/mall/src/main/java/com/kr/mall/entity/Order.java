package com.kr.mall.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 订单实体：对应数据库表 orders。
 * 与 OrderItem 是一对多关系，级联保存/删除明细。
 * 下单时会把收货人和优惠金额一并快照到订单上。
 */
@Entity
@Table(name = "orders", indexes = {
        @Index(name = "idx_orders_checkout_no", columnList = "checkout_no"),
        @Index(name = "idx_orders_user_created", columnList = "user_id,created_at"),
        @Index(name = "idx_orders_shop_created", columnList = "shop_id,created_at"),
        @Index(name = "idx_orders_status_created", columnList = "status,created_at")
})
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 下单用户 ID */
    @Column(nullable = false)
    private Long userId;

    /** 所属店铺 ID（B2B2C 拆单后每个订单归属一个店铺） */
    private Long shopId;

    /** 订单总金额（已扣优惠） */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount;

    /**
     * 订单状态：类型为 {@link OrderStatus} 枚举，库中存字符串（如 "PAID"）。
     * <p>
     * 合法流转见 {@link OrderStatus}：PENDING→PAID→SHIPPED→COMPLETED，
     * 仅 PENDING 可转 CANCELLED（取消时回补库存），终态不可再迁移。
     * 任何状态变更都必须走 OrderRepository 的条件 UPDATE，禁止直接赋值（除非是新建订单）。
     */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private OrderStatus status = OrderStatus.PENDING;

    /** 下单时间 */
    private LocalDateTime createdAt = LocalDateTime.now();

    /** 收货人姓名快照 */
    private String receiverName;

    /** 收货人电话快照 */
    private String receiverPhone;

    /** 收货地址快照 */
    @Column(length = 500)
    private String receiverAddress;

    /** 本单优惠金额（优惠券抵扣），默认 0 */
    @Column(precision = 10, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    /**
     * 本批次使用的优惠券记录 ID（user_coupons.id）；未用券为 null。
     * 取消订单时，只有"同一批次全部取消"才把券退回 UNUSED，避免部分取消后券被重复使用。
     */
    @Column(name = "user_coupon_id")
    private Long userCouponId;

    /**
     * 结算批次号（同一次 checkouts 请求按店铺拆出的多笔订单共享同一个值，即 X-Request-Id）。
     * 用于判断"整批订单是否都已取消"，从而决定优惠券能否退回。
     */
    @Column(name = "checkout_no", length = 64)
    private String checkoutNo;

    /**
     * 订单明细列表。
     * cascade = ALL：保存订单时级联保存明细；
     * orphanRemoval = true：从集合中移除的明细会被自动删除。
     * <p>
     * 注意：订单不做硬删除，取消只是状态迁移（{@link OrderStatus#CANCELLED}），
     * 因此订单被删除导致明细孤儿的情况不会出现；明细快照（名称/图片/价格）在生成时冻结。
     */
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @org.hibernate.annotations.BatchSize(size = 50)
    private List<OrderItem> items = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getShopId() { return shopId; }
    public void setShopId(Long shopId) { this.shopId = shopId; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public OrderStatus getStatus() { return status; }
    public void setStatus(OrderStatus status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getReceiverName() { return receiverName; }
    public void setReceiverName(String receiverName) { this.receiverName = receiverName; }
    public String getReceiverPhone() { return receiverPhone; }
    public void setReceiverPhone(String receiverPhone) { this.receiverPhone = receiverPhone; }
    public String getReceiverAddress() { return receiverAddress; }
    public void setReceiverAddress(String receiverAddress) { this.receiverAddress = receiverAddress; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }
    public Long getUserCouponId() { return userCouponId; }
    public void setUserCouponId(Long userCouponId) { this.userCouponId = userCouponId; }
    public String getCheckoutNo() { return checkoutNo; }
    public void setCheckoutNo(String checkoutNo) { this.checkoutNo = checkoutNo; }
    public List<OrderItem> getItems() { return items; }
    public void setItems(List<OrderItem> items) { this.items = items; }
}
