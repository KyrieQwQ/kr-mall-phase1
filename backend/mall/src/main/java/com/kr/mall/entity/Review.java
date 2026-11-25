package com.kr.mall.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 商品评价实体：对应数据库表 reviews。
 * 一个用户对某个订单中的商品可发表一条评价，含星级和文字内容。
 */
@Entity
@Table(name = "reviews",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_reviews_user_order_product",
                columnNames = {"user_id", "order_id", "product_id"}))
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 评价用户 ID */
    private Long userId;

    /** 被评价商品 ID */
    private Long productId;

    /**
     * 关联订单 ID，必填。
     * <p>
     * 发表评价时校验：订单属于当前用户、包含该商品、状态已支付或之后；
     * 同一用户在同一订单中对同一商品只能评价一次（唯一索引兜底并发）。
     */
    private Long orderId;

    /** 评分 1~5 星 */
    private Integer rating;

    /** 评价文字内容 */
    @Column(length = 500)
    private String content;

    /** 评价时间 */
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
