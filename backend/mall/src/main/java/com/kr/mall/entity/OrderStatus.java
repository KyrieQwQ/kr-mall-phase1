package com.kr.mall.entity;

import java.util.Map;
import java.util.Set;

/**
 * 订单状态与合法流转表（唯一权威定义）。
 * <p>
 * 流转：
 * <pre>
 * PENDING ──▶ PAID ──▶ SHIPPED ──▶ COMPLETED
 *    │          │          │            │
 *    │          │          └──▶ RETURNING ──▶ RETURN_SHIPPED ──▶ REFUNDED
 *    │          │                  │
 *    │          │                  └──▶ SHIPPED / COMPLETED（拒绝退货，恢复原状态）
 *    │          │
 *    │          └──▶ REFUNDING ──▶ REFUNDED（同意退款，回补库存与券）
 *    │                  │
 *    │                  └──▶ PAID（拒绝退款，订单恢复已支付）
 *    └──▶ CANCELLED（仅未支付可取消；取消时回补库存、退回优惠券）
 * </pre>
 * 说明：
 * <ul>
 *     <li>下单后订单为 PENDING（库存已预占），用户调用支付接口后变 PAID；</li>
 *     <li>CANCELLED 只能由 PENDING 进入；</li>
 *     <li>退款只支持未发货的 PAID 订单；REFUNDED 是终态；</li>
 *     <li>任何未在 {@link #ALLOWED} 中声明的迁移都必须被拒绝。</li>
 * </ul>
 */
public enum OrderStatus {

    PENDING("待支付"),
    PAID("已支付"),
    SHIPPED("已发货"),
    COMPLETED("已完成"),
    CANCELLED("已取消"),
    REFUNDING("退款审核中"),
    REFUNDED("已退款"),
    RETURNING("退货审核中"),
    RETURN_SHIPPED("退货已寄回");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** 合法迁移表：from -> 允许到达的 to 集合 */
    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = Map.of(
            PENDING, Set.of(PAID, CANCELLED),
            PAID, Set.of(SHIPPED, REFUNDING),
            REFUNDING, Set.of(REFUNDED, PAID),
            SHIPPED, Set.of(COMPLETED, RETURNING),
            COMPLETED, Set.of(RETURNING),
            CANCELLED, Set.of(),
            REFUNDED, Set.of(),
            RETURNING, Set.of(RETURN_SHIPPED, SHIPPED, COMPLETED),
            RETURN_SHIPPED, Set.of(REFUNDED)
    );

    /** 当前状态能否迁移到 target */
    public boolean canTransitionTo(OrderStatus target) {
        return target != null && ALLOWED.getOrDefault(this, Set.of()).contains(target);
    }

    /** 可以取消的状态集合：只有未支付订单可取消（取消需要回补库存与退券） */
    public static Set<OrderStatus> cancellable() {
        return Set.of(PENDING);
    }

    /** 可以申请退货的状态：已发货或已完成 */
    public static Set<OrderStatus> returnable() {
        return Set.of(SHIPPED, COMPLETED);
    }
}
