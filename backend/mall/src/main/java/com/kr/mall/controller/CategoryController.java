package com.kr.mall.controller;

import com.kr.mall.common.Result;
import com.kr.mall.entity.Category;
import com.kr.mall.repository.CategoryRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 前台分类接口。
 * <p>
 * 只返回平台公共分类（shopId 为 null）：
 * 商家的私有分类属于店铺内部数据，不应出现在所有访客都能看到的分类型表里。
 */
@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryRepository categoryRepository;

    public CategoryController(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @GetMapping
    public Result<List<Category>> list() {
        return Result.success(categoryRepository.findByShopIdIsNullOrderByIdAsc());
    }
}
