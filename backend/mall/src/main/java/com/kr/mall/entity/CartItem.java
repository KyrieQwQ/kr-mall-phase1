package com.kr.mall.entity;

import jakarta.persistence.*;

/**
 * 购物车项实体：对应数据库表 cart_items。
 * 一个用户对一个商品只有一条记录，数量累加——由唯一索引 uk_cart_user_product(user_id, product_id) 保证
 * （索引脚本见 docs/sql/01-cart-items-unique.sql）；应用层在冲突时回退为累加，
 * 因此索引缺失时行为退化为"先查后插"，并发下可能出现重复行。
 */
@Entity
@Table(name = "cart_items",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_cart_user_product", columnNames = {"user_id", "product_id"}))
public class CartItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 所属用户 ID */
    @Column(nullable = false)
    private Long userId;

    /** 商品 ID */
    @Column(nullable = false)
    private Long productId;

    /** 加入购物车的数量 */
    @Column(nullable = false)
    private Integer quantity = 1;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
}
