package com.kr.mall.entity;

import jakarta.persistence.*;

/**
 * 商品分类实体：对应数据库表 categories。
 * 商品通过 categoryId 逻辑关联到本类，不做物理外键约束。
 * <p>
 * B2B2C 模式下：shopId 为 null 表示平台公共分类；
 * shopId 有值表示某个商家自建的店铺专有分类。
 */
@Entity
@Table(name = "categories")
public class Category {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 分类名（如：毛绒玩具、生活用品） */
    @Column(nullable = false, length = 50)
    private String name;

    /** 分类图标，存 emoji（如 🧸 ☕），前端直接渲染 */
    @Column(length = 50)
    private String icon;

    /** 归属店铺 ID；null 表示平台公共分类 */
    private Long shopId;

    /** 创建分类：管理员传 shopId = null（公共分类），商家传自己的店铺 ID */
    public static Category of(String name, String icon, Long shopId) {
        Category category = new Category();
        category.setName(name.trim());
        category.setIcon(icon);
        category.setShopId(shopId);
        return category;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }
    public Long getShopId() { return shopId; }
    public void setShopId(Long shopId) { this.shopId = shopId; }
}
