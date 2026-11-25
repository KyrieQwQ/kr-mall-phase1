package com.kr.mall.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 筛选面板的可用选项与计数，来自当前筛选结果集。
 * <p>
 * 计数随筛选条件变化：用户每勾一项，面板上的数字就是勾完之后还能剩多少，
 * 不会出现「点了才发现是空的」。
 */
public record FacetView(
        List<FacetItem> brands,
        List<FacetGroup> specs,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        long total
) {

    /** 一个可勾选项：品牌或某个规格值 */
    public record FacetItem(Long id, String name, long count) {
    }

    /** 一组规格值 */
    public record FacetGroup(Long id, String name, List<FacetItem> values) {
    }
}
