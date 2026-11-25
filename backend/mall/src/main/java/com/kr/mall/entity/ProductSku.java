package com.kr.mall.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * SKU 实体：对应表 product_sku。一个规格值组合一行，是价格与库存的权威来源。
 * <p>
 * 约定：
 * <ul>
 *     <li>{@code specKey} 是规格值 ID 升序拼接的唯一键，用于阻止后台保存出重复组合；</li>
 *     <li>{@code specText} 是给人看的规格文本，下单时写入订单明细做快照，SKU 改名不回溯历史订单；</li>
 *     <li>删除 SKU 用 {@code active=false} 软删，不物理删——历史订单退款回补库存时 SKU 必须还在。</li>
 * </ul>
 */
@Entity
@Table(name = "product_sku", uniqueConstraints = {
        @UniqueConstraint(name = "uk_sku_product_spec", columnNames = {"product_id", "spec_key"})
}, indexes = {
        @Index(name = "idx_sku_product", columnList = "product_id")
})
public class ProductSku {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 所属商品 ID（逻辑外键，关联 products.id） */
    @Column(name = "product_id", nullable = false)
    private Long productId;

    /** 规格值 ID 升序用 "-" 连接，唯一标识一个组合 */
    @Column(name = "spec_key", nullable = false, length = 191)
    private String specKey;

    /** 规格文本快照，例如「黑 / 128GB」 */
    @Column(name = "spec_text", nullable = false, length = 255)
    private String specText;

    /** SKU 价格，下单以此为准，商品上的价格区间由它聚合而来 */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    /** SKU 库存，防超卖的唯一依据 */
    @Column(nullable = false)
    private Integer stock = 0;

    /** SKU 独立图，为空时回落到商品主图 */
    @Column(name = "image_url", length = 500)
    private String imageUrl;

    /** 是否可售：软删标记，false 的 SKU 不出现在买家端也不可下单 */
    @Column(nullable = false)
    private Boolean active = true;

    /** 乐观锁版本号，与原子扣减的 version + 1 配合 */
    @Version
    @Column(nullable = false, columnDefinition = "bigint default 0")
    private Long version;

    /**
     * 该 SKU 由哪些规格值组成。
     * <p>
     * 关联表 product_sku_spec_value 是筛选与 facet 统计的查询入口；
     * specKey 只用于唯一约束，不参与查询。
     */
    @ElementCollection(fetch = FetchType.LAZY)
    // 详情页要一次取回整页 SKU 的规格值；没这个注解会退化成逐条查询（N+1）
    @org.hibernate.annotations.BatchSize(size = 50)
    @CollectionTable(name = "product_sku_spec_value", joinColumns = @JoinColumn(name = "sku_id"))
    @Column(name = "spec_value_id", nullable = false)
    private Set<Long> specValueIds = new LinkedHashSet<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public String getSpecKey() { return specKey; }
    public void setSpecKey(String specKey) { this.specKey = specKey; }
    public String getSpecText() { return specText; }
    public void setSpecText(String specText) { this.specText = specText; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public Integer getStock() { return stock; }
    public void setStock(Integer stock) { this.stock = stock; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public Set<Long> getSpecValueIds() { return specValueIds; }
    public void setSpecValueIds(Set<Long> specValueIds) { this.specValueIds = specValueIds; }
}
