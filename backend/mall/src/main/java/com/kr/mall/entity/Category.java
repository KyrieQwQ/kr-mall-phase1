package com.kr.mall.entity;

import jakarta.persistence.*;

/**
 * 商品分类实体：对应数据库表 categories。
 * 商品通过 categoryId 逻辑关联到本类，不做物理外键约束。
 * <p>
 * 两级结构：parentId 为 null 是一级分类（频道），有值的是二级分类（商品只能挂二级）。
 * slug 用于 URL，例如 /c/digital；改名不会改变链接。
 */
@Entity
@Table(name = "categories", uniqueConstraints = {
        @UniqueConstraint(name = "uk_categories_slug", columnNames = "slug")
})
public class Category {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 分类名（如：数码、耳机音箱） */
    @Column(nullable = false, length = 50)
    private String name;

    /** URL 标识，全局唯一；为空表示该分类还没有可访问的频道页 */
    @Column(length = 64)
    private String slug;

    /** 分类图标，存 emoji（如 🎧 🔌），前端直接渲染 */
    @Column(length = 50)
    private String icon;

    /** 频道图，一级分类在首页楼层使用 */
    @Column(length = 500)
    private String image;

    /** 上级分类 ID；null 表示一级分类 */
    @Column(name = "parent_id")
    private Long parentId;

    /** 排序值，越小越靠前 */
    @Column(nullable = false)
    private Integer sort = 0;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }
    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }
    public String getImage() { return image; }
    public void setImage(String image) { this.image = image; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
}
