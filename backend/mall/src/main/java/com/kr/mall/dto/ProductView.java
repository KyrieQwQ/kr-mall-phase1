package com.kr.mall.dto;

import com.kr.mall.entity.Product;

import java.math.BigDecimal;

/**
 * 商品列表视图。
 * <p>
 * 价格是区间：不同 SKU 价格不同，列表只给最低价与最高价；库存给聚合值。
 * reviewCount / avgRating 只在详情接口填充，列表接口为 null，前端忽略即可。
 */
public record ProductView(
        Long id,
        String name,
        String subTitle,
        String description,
        String imageUrl,
        Long brandId,
        String brandName,
        Long categoryId,
        Long shopId,
        String shopName,
        Boolean active,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        Integer totalStock,
        Boolean hasStock,
        Integer sales,
        Long reviewCount,
        Double avgRating
) {

    public static ProductView from(Product p, String shopName, String brandName) {
        return from(p, shopName, brandName, null, null);
    }

    public static ProductView from(Product p, String shopName, String brandName,
                                   Long reviewCount, Double avgRating) {
        int stock = p.getTotalStock() == null ? 0 : p.getTotalStock();
        return new ProductView(p.getId(), p.getName(), p.getSubTitle(), p.getDescription(),
                p.getImageUrl(), p.getBrandId(), brandName, p.getCategoryId(), p.getShopId(),
                shopName, p.getActive(), p.getMinPrice(), p.getMaxPrice(), stock, stock > 0,
                p.getSales(), reviewCount, avgRating);
    }
}
