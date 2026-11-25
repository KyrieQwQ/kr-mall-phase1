package com.kr.mall.controller;

import com.kr.mall.common.Result;
import com.kr.mall.dto.CategoryTreeView;
import com.kr.mall.service.CategoryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 前台分类接口：返回两级分类树（一级是频道，二级是商品挂载点）。
 * <p>
 * 公开访问，不需要登录。
 */
@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public Result<List<CategoryTreeView>> tree() {
        return Result.success(categoryService.tree());
    }
}
