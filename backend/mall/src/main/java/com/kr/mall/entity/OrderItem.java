package com.kr.mall.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "order_items")
public class OrderItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 所属订单。
     * <p>
     * 显式 LAZY：订单列表按 orderId 批量查明细时，不应该因为这里的 EAGER 再逐条回查订单。
     * 需要订单 ID 时直接取代理的 id，不会触发 SQL。
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    @JsonIgnore   // 切断 Order <-> OrderItem 双向 JSON 序列化死循环
    private Order order;

    @Column(nullable = false)
    private Long productId;

    /** 下单的 SKU：取消与退款的库存回补必须回到这一个规格上 */
    @Column(name = "sku_id", nullable = false)
    private Long skuId;

    /** 规格文本快照，例如「黑 / 128GB」；SKU 改名不回溯历史订单 */
    @Column(name = "sku_spec_text", length = 255)
    private String skuSpecText;

    // 订单商品快照（防止商品被删除/改名后订单数据丢失）
    @Column(length = 100)
    private String productName;

    @Column(length = 500)
    private String productImage;

    @Column(nullable = false)
    private Integer quantity;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Order getOrder() { return order; }
    public void setOrder(Order order) { this.order = order; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Long getSkuId() { return skuId; }
    public void setSkuId(Long skuId) { this.skuId = skuId; }
    public String getSkuSpecText() { return skuSpecText; }
    public void setSkuSpecText(String skuSpecText) { this.skuSpecText = skuSpecText; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getProductImage() { return productImage; }
    public void setProductImage(String productImage) { this.productImage = productImage; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
}
