package com.kr.mall.dto;

import java.util.List;

/**
 * 规格组视图：一个规格维度及其可选值。
 * <p>
 * 由可售 SKU 反推而来，不接受后台直接维护——没有被任何 SKU 使用的规格值不会出现在这里。
 */
public record SpecGroupView(Long id, String name, List<Value> values) {

    /** 规格值：id 用于和 SKU 的 specValueIds 对齐 */
    public record Value(Long id, String value) {
    }
}
