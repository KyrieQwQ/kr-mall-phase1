package com.kr.mall.entity;

import jakarta.persistence.*;

/**
 * 商品参数：对应表 product_params，用于详情页参数表与多商品对比。
 * <p>
 * 参数不是规格：参数不影响购买，不产生价格与库存差异，因此不参与筛选，只做展示与对比。
 */
@Entity
@Table(name = "product_params", uniqueConstraints = {
        @UniqueConstraint(name = "uk_params_product_name", columnNames = {"product_id", "name"})
})
public class ProductParam {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 所属商品 ID（逻辑外键，关联 products.id） */
    @Column(name = "product_id", nullable = false)
    private Long productId;

    /** 参数名，例如「屏幕尺寸」 */
    @Column(nullable = false, length = 50)
    private String name;

    /** 参数值，例如「6.7 英寸」。列名用 param_value，避开 SQL 关键字 value */
    @Column(name = "param_value", nullable = false, length = 255)
    private String value;

    /** 排序值 */
    @Column(nullable = false)
    private Integer sort = 0;

    /** 是否参与商品对比：false 的参数只在详情页展示 */
    @Column(nullable = false)
    private Boolean comparable = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getValue() { return value; }
    public void setValue(String value) { this.value = value; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
    public Boolean getComparable() { return comparable; }
    public void setComparable(Boolean comparable) { this.comparable = comparable; }
}
