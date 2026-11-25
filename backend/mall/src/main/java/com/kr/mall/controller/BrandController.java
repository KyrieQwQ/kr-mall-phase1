package com.kr.mall.controller;

import com.kr.mall.common.Result;
import com.kr.mall.dto.BrandView;
import com.kr.mall.service.BrandService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 前台品牌接口：品牌馆列表与详情。公开访问。
 */
@RestController
@RequestMapping("/api/brands")
public class BrandController {

    private final BrandService brandService;

    public BrandController(BrandService brandService) {
        this.brandService = brandService;
    }

    @GetMapping
    public Result<List<BrandView>> list() {
        return Result.success(brandService.listActive());
    }

    @GetMapping("/{id}")
    public Result<BrandView> detail(@PathVariable Long id) {
        return Result.success(brandService.getActive(id));
    }
}
