package com.kr.mall.entity;

import jakarta.persistence.*;

/**
 * 商品规格组：对应表 product_spec_group，例如「颜色」「容量」。
 * <p>
 * 规格组是商品级的：同名的组在不同商品之间没有关系，因此不建全局字典。
 * 一个商品的 SKU 组合 = 各规格组各取一个值做笛卡尔积。
 */
@Entity
@Table(name = "product_spec_group", uniqueConstraints = {
        @UniqueConstraint(name = "uk_psg_product_name", columnNames = {"product_id", "name"})
})
public class ProductSpecGroup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 所属商品 ID（逻辑外键，关联 products.id） */
    @Column(name = "product_id", nullable = false)
    private Long productId;

    /** 规格组名称，同一商品内唯一 */
    @Column(nullable = false, length = 30)
    private String name;

    /** 排序值，决定详情页与 SKU 键中的组顺序 */
    @Column(nullable = false)
    private Integer sort = 0;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
}
