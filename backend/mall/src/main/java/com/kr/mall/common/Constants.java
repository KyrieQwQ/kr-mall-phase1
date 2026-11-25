package com.kr.mall.common;

/**
 * 全局常量。
 * <p>
 * 收敛 Java 代码中的字符串/数值，避免同一语义在多个类里各写一份而漂移。
 * 实体字段默认值也引用本类；数据库列与 JPQL 内的字面量保持原样（迁移脚本与 SQL 语义不变）。
 */
public final class Constants {

    private Constants() {
    }

    /** 单个商品在购物车中的数量上限（DTO 校验与服务层校验共用） */
    public static final int MAX_CART_QUANTITY = 999;

    /** 领取优惠券后的有效期（天） */
    public static final int COUPON_VALID_DAYS = 30;

    // ---------------- 用户角色 ----------------
    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_MERCHANT = "MERCHANT";
    public static final String ROLE_USER = "USER";

    // ---------------- 账号 / 店铺 / 优惠券状态 ----------------
    public static final String USER_STATUS_ACTIVE = "ACTIVE";
    public static final String USER_STATUS_BANNED = "BANNED";
    public static final String SHOP_STATUS_ACTIVE = "ACTIVE";
    public static final String SHOP_STATUS_CLOSED = "CLOSED";
    /** 商家刚注册，等待平台审核；审核前不能使用商家接口 */
    public static final String SHOP_STATUS_PENDING = "PENDING";
    public static final String SHOP_STATUS_REJECTED = "REJECTED";
    public static final String COUPON_STATUS_UNUSED = "UNUSED";

    // ---------------- 退款状态 ----------------
    public static final String REFUND_STATUS_PENDING = "PENDING";
    /** 仅退款完成；退货场景表示「同意退货，等待买家寄回」 */
    public static final String REFUND_STATUS_APPROVED = "APPROVED";
    public static final String REFUND_STATUS_SHIPPED = "SHIPPED";
    public static final String REFUND_STATUS_REFUNDED = "REFUNDED";
    public static final String REFUND_STATUS_REJECTED = "REJECTED";

    // ---------------- 售后类型 ----------------
    /** 未发货仅退款 */
    public static final String REFUND_TYPE_REFUND = "REFUND";
    /** 已发货/已完成退货退款 */
    public static final String REFUND_TYPE_RETURN = "RETURN";
}
