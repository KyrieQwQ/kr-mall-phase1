package com.kr.mall.controller;

import com.kr.mall.common.PageResult;
import com.kr.mall.common.Result;
import com.kr.mall.dto.CompareView;
import com.kr.mall.dto.FacetView;
import com.kr.mall.dto.ProductDetailView;
import com.kr.mall.dto.ProductSearchQuery;
import com.kr.mall.dto.ProductView;
import com.kr.mall.service.ProductQueryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/**
 * 前台商品接口：列表（筛选 + 排序）、筛选面板、参数对比与详情。
 * <p>
 * 公开访问，不需要登录。列表查询参数完全由 URL 决定，前端可以把筛选状态整条拼进链接，
 * 刷新、分享、前进后退都不会丢。
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductQueryService productQueryService;

    public ProductController(ProductQueryService productQueryService) {
        this.productQueryService = productQueryService;
    }

    /**
     * 商品分页列表。
     *
     * @param category 频道 slug，例如 digital；命中一级分类时包含其二级分类
     * @param brand    品牌 ID，可重复传多个，同维度是「或」
     * @param price    价格区间，形如 1000-3000，两端都可省略，例如 1000- 或 -3000
     * @param spec     规格筛选，可重复传，形如 颜色:黑；不同规格组之间是「且」
     * @param q        名称关键字
     * @param sort     default / price_asc / price_desc / sales_desc / new
     */
    @GetMapping
    public Result<PageResult<ProductView>> list(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) List<Long> brand,
            @RequestParam(required = false) String price,
            @RequestParam(required = false) List<String> spec,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "default") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.success(productQueryService.search(
                query(categoryId, category, brand, price, spec, q, sort, page, size)));
    }

    /** 筛选面板：当前结果集里的品牌、规格值与价格区间 */
    @GetMapping("/facets")
    public Result<FacetView> facets(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) List<Long> brand,
            @RequestParam(required = false) String price,
            @RequestParam(required = false) List<String> spec,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "default") String sort) {
        return Result.success(productQueryService.facets(
                query(categoryId, category, brand, price, spec, q, sort, 0, 1)));
    }

    /** 参数对比：最多 4 个商品 */
    @GetMapping("/compare")
    public Result<CompareView> compare(@RequestParam List<Long> ids) {
        return Result.success(productQueryService.compare(ids));
    }

    /** 商品详情 */
    @GetMapping("/{id}")
    public Result<ProductDetailView> detail(@PathVariable Long id) {
        return Result.success(productQueryService.detail(id));
    }

    private ProductSearchQuery query(Long categoryId, String category, List<Long> brand,
                                     String price, List<String> spec, String q,
                                     String sort, int page, int size) {
        BigDecimal minPrice = null;
        BigDecimal maxPrice = null;
        if (price != null && !price.isBlank()) {
            String[] parts = price.split("-", 2);
            minPrice = parseAmount(parts.length > 0 ? parts[0] : null);
            maxPrice = parseAmount(parts.length > 1 ? parts[1] : null);
            // 传反了就交换，不因为一个手滑把结果打成空
            if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
                BigDecimal swap = minPrice;
                minPrice = maxPrice;
                maxPrice = swap;
            }
        }
        return new ProductSearchQuery(categoryId, category, brand, minPrice, maxPrice,
                spec, q, sort, page, size);
    }

    private BigDecimal parseAmount(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
