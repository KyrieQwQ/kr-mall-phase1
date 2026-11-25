package com.kr.mall.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品实体：对应数据库表 products。
 * B2B2C 模式下商品通过 shopId 归属到具体店铺。
 */
@Entity
@Table(name = "products", indexes = {
        @Index(name = "idx_products_shop_active", columnList = "shop_id,active"),
        @Index(name = "idx_products_category_active", columnList = "category_id,active")
})
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 商品名称 */
    @Column(nullable = false, length = 100)
    private String name;

    /** 商品描述，最多 500 字 */
    @Column(length = 500)
    private String description;

    /** 卖点短句，列表卡片与详情页标题下方展示 */
    @Column(name = "sub_title", length = 100)
    private String subTitle;

    /**
     * 单价，精度 10 位、小数 2 位。
     * <p>
     * 多规格改造后该字段不再接受直接写入：它由 SKU 的最低价镜像而来，
     * 只用于尚未迁移到 SKU 的旧读取路径，V3 迁移会删除该列。
     */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price = BigDecimal.ZERO;

    /**
     * 库存数量。
     * <p>
     * 同 price：由可售 SKU 库存汇总镜像而来，V3 迁移会删除该列。
     */
    @Column(nullable = false)
    private Integer stock = 0;

    /** 可售 SKU 的最低价格，列表排序与「¥x 起」展示用 */
    @Column(name = "min_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal minPrice = BigDecimal.ZERO;

    /** 可售 SKU 的最高价格，与 minPrice 不同时列表展示价格区间 */
    @Column(name = "max_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal maxPrice = BigDecimal.ZERO;

    /** 可售 SKU 库存汇总，只用于展示；防超卖用的是 SKU 上的原子扣减 */
    @Column(name = "total_stock", nullable = false)
    private Integer totalStock = 0;

    /** 销量，用于「销量优先」排序 */
    @Column(nullable = false)
    private Integer sales = 0;

    /** 品牌 ID（逻辑外键，关联 brands.id） */
    @Column(name = "brand_id")
    private Long brandId;

    /** 商品主图 URL */
    @Column(length = 500)
    private String imageUrl;

    /** 所属分类 ID（逻辑外键，关联 categories.id） */
    private Long categoryId;

    /** 所属店铺 ID（B2B2C 数据隔离字段） */
    private Long shopId;

    /** 是否上架：true 上架 / false 下架 */
    private Boolean active = true;

    /**
     * 乐观锁版本号。
     * <p>
     * 库存扣减/回补的原子 UPDATE 会同步 version + 1；后台编辑商品时如果读到的是旧版本，
     * Hibernate 在提交时会发现版本已变化并拒绝写入，避免把并发下单扣掉的库存覆盖回去。
     * <p>
     * columnDefinition 带默认值，是为了让已有数据的库能直接 ALTER 加列成功。
     */
    @Version
    @Column(nullable = false, columnDefinition = "bigint default 0")
    private Long version;

    /** 创建时间，用于「最新上架」排序 */
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getSubTitle() { return subTitle; }
    public void setSubTitle(String subTitle) { this.subTitle = subTitle; }
    public BigDecimal getMinPrice() { return minPrice; }
    public void setMinPrice(BigDecimal minPrice) { this.minPrice = minPrice; }
    public BigDecimal getMaxPrice() { return maxPrice; }
    public void setMaxPrice(BigDecimal maxPrice) { this.maxPrice = maxPrice; }
    public Integer getTotalStock() { return totalStock; }
    public void setTotalStock(Integer totalStock) { this.totalStock = totalStock; }
    public Integer getSales() { return sales; }
    public void setSales(Integer sales) { this.sales = sales; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public Integer getStock() { return stock; }
    public void setStock(Integer stock) { this.stock = stock; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public Long getShopId() { return shopId; }
    public void setShopId(Long shopId) { this.shopId = shopId; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}
