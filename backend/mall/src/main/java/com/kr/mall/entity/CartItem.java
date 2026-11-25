package com.kr.mall.entity;

import jakarta.persistence.*;

/**
 * 购物车项实体：对应数据库表 cart_items。
 * <p>
 * 同一个用户对同一个 SKU 只有一条记录，数量累加——由唯一索引 uk_cart_user_sku(user_id, sku_id) 保证。
 * 应用层在冲突时回退为累加，因此索引缺失时行为退化为「先查后插」，并发下可能出现重复行。
 * <p>
 * productId 仍然保留：结算要按店铺聚合、购物车要展示商品信息，避免每行再查一次 SKU 才能拿到商品。
 */
@Entity
@Table(name = "cart_items",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_cart_user_sku", columnNames = {"user_id", "sku_id"}))
public class CartItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 所属用户 ID */
    @Column(nullable = false)
    private Long userId;

    /** 商品 ID（冗余，便于按店铺聚合与展示） */
    @Column(nullable = false)
    private Long productId;

    /** 选中的 SKU ID */
    @Column(name = "sku_id", nullable = false)
    private Long skuId;

    /** 规格文本快照，例如「黑 / 128GB」，加购时的规格在购物车里要能看见 */
    @Column(name = "spec_text", length = 255)
    private String specText;

    /** 加入购物车的数量 */
    @Column(nullable = false)
    private Integer quantity = 1;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Long getSkuId() { return skuId; }
    public void setSkuId(Long skuId) { this.skuId = skuId; }
    public String getSpecText() { return specText; }
    public void setSpecText(String specText) { this.specText = specText; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
}
