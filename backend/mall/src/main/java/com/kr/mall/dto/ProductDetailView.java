package com.kr.mall.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商品详情视图：商品信息 + 品牌 + 规格矩阵 + SKU 列表 + 参数表 + 评价摘要。
 * <p>
 * 一次请求返回详情页需要的全部数据，前端不再为规格或参数各发一次请求。
 */
public record ProductDetailView(
        Long id,
        String name,
        String subTitle,
        String description,
        String imageUrl,
        Long categoryId,
        Long shopId,
        String shopName,
        Boolean active,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        Integer totalStock,
        Boolean hasStock,
        Integer sales,
        BrandView brand,
        List<SpecGroupView> specs,
        List<SkuView> skus,
        List<ParamView> params,
        Long reviewCount,
        Double avgRating
) {
}
