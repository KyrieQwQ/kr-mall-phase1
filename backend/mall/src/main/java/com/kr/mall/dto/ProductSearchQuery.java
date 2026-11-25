package com.kr.mall.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商品筛选查询：频道页、品牌馆、搜索页共用同一套参数。
 * <p>
 * categoryId 与 categorySlug 二选一：slug 是 URL 上的稳定标识，
 * 命中一级分类时会把它的二级分类一起纳入；brandIds 同维度是「或」，specs 不同组之间是「且」。
 *
 * @param specs 形如 ["颜色:黑", "容量:128GB"]，同组多值即同组内「或」
 */
public record ProductSearchQuery(
        Long categoryId,
        String categorySlug,
        List<Long> brandIds,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        List<String> specs,
        String keyword,
        String sort,
        int page,
        int size
) {
}
