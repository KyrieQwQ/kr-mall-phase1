package com.kr.mall.dto;

import com.kr.mall.entity.Product;

import java.math.BigDecimal;

/**
 * 商品视图：实体 + 所属店铺名称，避免前端为了显示店铺名再发请求。
 * <p>
 * reviewCount / avgRating 只在详情接口填充；列表接口为 null，前端忽略即可。
 */
public record ProductView(
        Long id,
        String name,
        String description,
        BigDecimal price,
        Integer stock,
        String imageUrl,
        Long categoryId,
        Long shopId,
        Boolean active,
        String shopName,
        Long reviewCount,
        Double avgRating
) {

    public static ProductView from(Product p, String shopName) {
        return from(p, shopName, null, null);
    }

    public static ProductView from(Product p, String shopName, Long reviewCount, Double avgRating) {
        return new ProductView(p.getId(), p.getName(), p.getDescription(), p.getPrice(),
                p.getStock(), p.getImageUrl(), p.getCategoryId(), p.getShopId(), p.getActive(),
                shopName, reviewCount, avgRating);
    }
}
