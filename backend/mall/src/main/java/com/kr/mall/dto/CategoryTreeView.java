package com.kr.mall.dto;

import java.util.List;

/**
 * 分类树节点：一级分类（频道）带二级分类，二级分类的 children 为空数组。
 * <p>
 * productCount 是该分类（一级含其子分类）下的商品数，后台列表与频道页都能直接用。
 */
public record CategoryTreeView(
        Long id,
        String name,
        String slug,
        String icon,
        String image,
        Integer sort,
        long productCount,
        List<CategoryTreeView> children
) {
}
