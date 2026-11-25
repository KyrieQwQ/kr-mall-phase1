package com.kr.mall.entity;

import jakarta.persistence.*;

/**
 * 商品规格值：对应表 product_spec_value，例如「黑」「128GB」。
 * <p>
 * productId 是冗余字段：规格值清理、facet 统计都按商品过滤，存一份可以省一次 join。
 */
@Entity
@Table(name = "product_spec_value", uniqueConstraints = {
        @UniqueConstraint(name = "uk_psv_group_value", columnNames = {"group_id", "value"})
}, indexes = {
        @Index(name = "idx_psv_product", columnList = "product_id")
})
public class ProductSpecValue {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 所属规格组 ID（逻辑外键，关联 product_spec_group.id） */
    @Column(name = "group_id", nullable = false)
    private Long groupId;

    /** 所属商品 ID（冗余，便于按商品批量处理） */
    @Column(name = "product_id", nullable = false)
    private Long productId;

    /** 规格值文本，同一组内唯一。列名用 spec_value，避开 SQL 关键字 value */
    @Column(name = "spec_value", nullable = false, length = 50)
    private String value;

    /** 排序值 */
    @Column(nullable = false)
    private Integer sort = 0;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getGroupId() { return groupId; }
    public void setGroupId(Long groupId) { this.groupId = groupId; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public String getValue() { return value; }
    public void setValue(String value) { this.value = value; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
}
