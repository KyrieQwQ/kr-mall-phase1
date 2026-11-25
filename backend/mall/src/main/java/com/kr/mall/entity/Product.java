package com.kr.mall.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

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

    /** 单价，精度 10 位、小数 2 位 */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    /** 库存数量 */
    @Column(nullable = false)
    private Integer stock = 100;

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

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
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
