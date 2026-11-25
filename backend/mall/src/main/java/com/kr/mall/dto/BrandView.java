package com.kr.mall.dto;

import com.kr.mall.entity.Brand;

/** 品牌视图 */
public record BrandView(
        Long id,
        String name,
        String logo,
        String description,
        Integer sort,
        String status
) {
    public static BrandView from(Brand b) {
        return new BrandView(b.getId(), b.getName(), b.getLogo(), b.getDescription(),
                b.getSort(), b.getStatus());
    }
}
