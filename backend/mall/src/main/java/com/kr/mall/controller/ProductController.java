package com.kr.mall.controller;

import com.kr.mall.common.PageResult;
import com.kr.mall.common.Result;
import com.kr.mall.dto.ProductView;
import com.kr.mall.service.ProductService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 前台商品接口：分页列表（分类筛选 + 关键字搜索）与详情。
 * <p>
 * 公开访问，不需要登录。
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    /** 商品分页列表 */
    @GetMapping
    public Result<PageResult<ProductView>> list(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.success(productService.search(categoryId, keyword, page, size));
    }

    /** 商品详情 */
    @GetMapping("/{id}")
    public Result<ProductView> detail(@PathVariable Long id) {
        return Result.success(productService.detail(id));
    }
}
