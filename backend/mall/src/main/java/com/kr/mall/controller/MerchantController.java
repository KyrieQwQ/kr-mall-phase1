package com.kr.mall.controller;

import com.kr.mall.common.AuthContext;
import com.kr.mall.common.PageResult;
import com.kr.mall.common.Result;
import com.kr.mall.dto.AnalyticsView;
import com.kr.mall.dto.CategoryRequest;
import com.kr.mall.dto.MerchantDashboardView;
import com.kr.mall.dto.OrderView;
import com.kr.mall.dto.ProductSaveRequest;
import com.kr.mall.dto.ProductView;
import com.kr.mall.dto.RefundDecisionRequest;
import com.kr.mall.dto.RefundView;
import com.kr.mall.dto.ShopUpdateRequest;
import com.kr.mall.entity.Category;
import com.kr.mall.entity.Shop;
import com.kr.mall.service.AnalyticsService;
import com.kr.mall.service.MerchantService;
import com.kr.mall.service.RefundService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 商家自治后台接口。
 * <p>
 * 鉴权与 shopId 注入由 MerchantInterceptor 完成；本类所有方法都只操作当前店铺的数据。
 */
@RestController
@RequestMapping("/api/merchant")
public class MerchantController {

    private final MerchantService merchantService;
    private final RefundService refundService;
    private final AnalyticsService analyticsService;

    public MerchantController(MerchantService merchantService, RefundService refundService,
                              AnalyticsService analyticsService) {
        this.merchantService = merchantService;
        this.refundService = refundService;
        this.analyticsService = analyticsService;
    }

    @GetMapping("/dashboard")
    public Result<MerchantDashboardView> dashboard(HttpServletRequest request) {
        return Result.success(merchantService.dashboard(AuthContext.shopId(request)));
    }

    /** 经营看板：趋势、分类占比、状态占比与热销排行，支持 1~365 天窗口 */
    @GetMapping("/analytics")
    public Result<AnalyticsView> analytics(@RequestParam(defaultValue = "30") int days,
                                           HttpServletRequest request) {
        return Result.success(analyticsService.analyze(AuthContext.shopId(request), days));
    }

    // ---------------- 商品 ----------------

    @GetMapping("/products")
    public Result<PageResult<ProductView>> products(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request) {
        return Result.success(merchantService.products(AuthContext.shopId(request), page, size));
    }

    @PostMapping("/products")
    public Result<ProductView> addProduct(@Valid @RequestBody ProductSaveRequest body,
                                          HttpServletRequest request) {
        return Result.success(merchantService.addProduct(AuthContext.shopId(request), body));
    }

    @PutMapping("/products/{id}")
    public Result<ProductView> updateProduct(@PathVariable Long id,
                                             @Valid @RequestBody ProductSaveRequest body,
                                             HttpServletRequest request) {
        return Result.success(merchantService.updateProduct(AuthContext.shopId(request), id, body));
    }

    @DeleteMapping("/products/{id}")
    public Result<Void> deleteProduct(@PathVariable Long id, HttpServletRequest request) {
        merchantService.deleteProduct(AuthContext.shopId(request), id);
        return Result.success();
    }

    // ---------------- 订单 ----------------

    @GetMapping("/orders")
    public Result<PageResult<OrderView>> orders(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request) {
        return Result.success(merchantService.orders(
                AuthContext.shopId(request), status, page, size));
    }

    @PutMapping("/orders/{id}/ship")
    public Result<Void> ship(@PathVariable Long id, HttpServletRequest request) {
        merchantService.ship(AuthContext.shopId(request), id);
        return Result.success();
    }

    // ---------------- 退款 ----------------

    @GetMapping("/refunds")
    public Result<PageResult<RefundView>> refunds(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request) {
        return Result.success(refundService.merchantPage(
                AuthContext.shopId(request), status, page, size));
    }

    @PutMapping("/refunds/{id}/approve")
    public Result<Void> approveRefund(@PathVariable Long id,
                                      @Valid @RequestBody(required = false) RefundDecisionRequest body,
                                      HttpServletRequest request) {
        refundService.approveByMerchant(AuthContext.shopId(request), id,
                body == null ? null : body.note());
        return Result.success();
    }

    @PutMapping("/refunds/{id}/reject")
    public Result<Void> rejectRefund(@PathVariable Long id,
                                     @Valid @RequestBody(required = false) RefundDecisionRequest body,
                                     HttpServletRequest request) {
        refundService.rejectByMerchant(AuthContext.shopId(request), id,
                body == null ? null : body.note());
        return Result.success();
    }

    /** 确认收到退货并完成退款 */
    @PutMapping("/refunds/{id}/receive")
    public Result<Void> receiveRefund(@PathVariable Long id,
                                      @Valid @RequestBody(required = false) RefundDecisionRequest body,
                                      HttpServletRequest request) {
        refundService.receiveByMerchant(AuthContext.shopId(request), id,
                body == null ? null : body.note());
        return Result.success();
    }

    // ---------------- 店铺 ----------------

    @GetMapping("/shop")
    public Result<Shop> shop(HttpServletRequest request) {
        return Result.success(merchantService.shop(AuthContext.shopId(request)));
    }

    @PutMapping("/shop")
    public Result<Shop> updateShop(@Valid @RequestBody ShopUpdateRequest body,
                                   HttpServletRequest request) {
        return Result.success(merchantService.updateShop(AuthContext.shopId(request), body));
    }

    // ---------------- 分类 ----------------

    @GetMapping("/categories")
    public Result<List<Category>> categories(HttpServletRequest request) {
        return Result.success(merchantService.categories(AuthContext.shopId(request)));
    }

    @PostMapping("/categories")
    public Result<Category> addCategory(@Valid @RequestBody CategoryRequest body,
                                        HttpServletRequest request) {
        return Result.success(merchantService.addCategory(AuthContext.shopId(request), body));
    }

    @DeleteMapping("/categories/{id}")
    public Result<Void> deleteCategory(@PathVariable Long id, HttpServletRequest request) {
        merchantService.deleteCategory(AuthContext.shopId(request), id);
        return Result.success();
    }
}
