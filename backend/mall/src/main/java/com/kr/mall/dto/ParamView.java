package com.kr.mall.dto;

import com.kr.mall.entity.ProductParam;

/** 商品参数视图 */
public record ParamView(String name, String value, Boolean comparable) {
    public static ParamView from(ProductParam p) {
        return new ParamView(p.getName(), p.getValue(), p.getComparable());
    }
}
