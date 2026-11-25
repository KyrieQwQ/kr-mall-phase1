package com.kr.mall.dto;

import com.kr.mall.entity.Category;

/** 分类视图：附带该分类下的商品数量，后台列表无需再拉全量商品做前端统计。 */
public record CategoryView(
        Long id,
        String name,
        String icon,
        Long shopId,
        long productCount
) {

    public static CategoryView from(Category c, long productCount) {
        return new CategoryView(c.getId(), c.getName(), c.getIcon(), c.getShopId(), productCount);
    }
}
