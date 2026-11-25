package com.kr.mall.controller;

import com.kr.mall.common.PageResult;
import com.kr.mall.common.Result;
import com.kr.mall.dto.CategoryRequest;
import com.kr.mall.dto.CategoryTreeView;
import com.kr.mall.dto.OrderView;
import com.kr.mall.dto.ProductDetailView;
import com.kr.mall.dto.ProductSaveRequest;
import com.kr.mall.dto.ProductView;
import com.kr.mall.dto.RefundDecisionRequest;
import com.kr.mall.dto.RefundView;
import com.kr.mall.dto.UserView;
import com.kr.mall.entity.Category;
import com.kr.mall.entity.Shop;
import com.kr.mall.dto.BrandRequest;
import com.kr.mall.dto.BrandView;
import com.kr.mall.entity.Brand;
import com.kr.mall.service.AdminService;
import com.kr.mall.service.BrandService;
import com.kr.mall.service.RefundService;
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
 * 平台管理员后台接口。
 * <p>
 * 必须是 ADMIN 角色（由 AdminInterceptor 校验）。
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;
    private final RefundService refundService;
    private final BrandService brandService;

    public AdminController(AdminService adminService, RefundService refundService,
                           BrandService brandService) {
        this.adminService = adminService;
        this.refundService = refundService;
        this.brandService = brandService;
    }

    // ---------------- 商品 ----------------

    @GetMapping("/products")
    public Result<PageResult<ProductView>> products(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.success(adminService.products(page, size));
    }

    @GetMapping("/products/{id}")
    public Result<ProductDetailView> productDetail(@PathVariable Long id) {
        return Result.success(adminService.productDetail(id));
    }

    @PostMapping("/products")
    public Result<ProductView> addProduct(@Valid @RequestBody ProductSaveRequest body) {
        return Result.success(adminService.addProduct(body));
    }

    @PutMapping("/products/{id}")
    public Result<ProductView> updateProduct(@PathVariable Long id,
                                             @Valid @RequestBody ProductSaveRequest body) {
        return Result.success(adminService.updateProduct(id, body));
    }

    @DeleteMapping("/products/{id}")
    public Result<Void> deleteProduct(@PathVariable Long id) {
        adminService.deleteProduct(id);
        return Result.success();
    }

    // ---------------- 分类 ----------------

    @GetMapping("/categories")
    public Result<List<CategoryTreeView>> categories() {
        return Result.success(adminService.categories());
    }

    @PostMapping("/categories")
    public Result<Category> addCategory(@Valid @RequestBody CategoryRequest body) {
        return Result.success(adminService.addCategory(body));
    }

    @PutMapping("/categories/{id}")
    public Result<Category> updateCategory(@PathVariable Long id,
                                           @Valid @RequestBody CategoryRequest body) {
        return Result.success(adminService.updateCategory(id, body));
    }

    @DeleteMapping("/categories/{id}")
    public Result<Void> deleteCategory(@PathVariable Long id) {
        adminService.deleteCategory(id);
        return Result.success();
    }


    // ---------------- 品牌 ----------------

    @GetMapping("/brands")
    public Result<List<BrandView>> brands() {
        return Result.success(brandService.listAll());
    }

    @PostMapping("/brands")
    public Result<Brand> addBrand(@Valid @RequestBody BrandRequest body) {
        return Result.success(brandService.create(body));
    }

    @PutMapping("/brands/{id}")
    public Result<Brand> updateBrand(@PathVariable Long id,
                                     @Valid @RequestBody BrandRequest body) {
        return Result.success(brandService.update(id, body));
    }

    @DeleteMapping("/brands/{id}")
    public Result<Void> deleteBrand(@PathVariable Long id) {
        brandService.delete(id);
        return Result.success();
    }

    // ---------------- 订单 ----------------

    @GetMapping("/orders")
    public Result<PageResult<OrderView>> orders(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.success(adminService.orders(status, page, size));
    }

    @PutMapping("/orders/{id}/status")
    public Result<Void> updateOrderStatus(@PathVariable Long id,
                                          @RequestParam String status) {
        adminService.updateOrderStatus(id, status);
        return Result.success();
    }

    // ---------------- 退款 ----------------

    @GetMapping("/refunds")
    public Result<PageResult<RefundView>> refunds(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.success(refundService.adminPage(status, page, size));
    }

    @PutMapping("/refunds/{id}/approve")
    public Result<Void> approveRefund(@PathVariable Long id,
                                      @Valid @RequestBody(required = false) RefundDecisionRequest body) {
        refundService.approveByAdmin(id, body == null ? null : body.note());
        return Result.success();
    }

    @PutMapping("/refunds/{id}/reject")
    public Result<Void> rejectRefund(@PathVariable Long id,
                                     @Valid @RequestBody(required = false) RefundDecisionRequest body) {
        refundService.rejectByAdmin(id, body == null ? null : body.note());
        return Result.success();
    }

    /** 确认收到退货并完成退款 */
    @PutMapping("/refunds/{id}/receive")
    public Result<Void> receiveRefund(@PathVariable Long id,
                                      @Valid @RequestBody(required = false) RefundDecisionRequest body) {
        refundService.receiveByAdmin(id, body == null ? null : body.note());
        return Result.success();
    }

    // ---------------- 用户 ----------------

    @GetMapping("/users")
    public Result<PageResult<UserView>> users(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.success(adminService.users(page, size));
    }

    @PutMapping("/users/{id}/status")
    public Result<Void> updateUserStatus(@PathVariable Long id,
                                         @RequestParam String status) {
        adminService.updateUserStatus(id, status);
        return Result.success();
    }

    // ---------------- 店铺 ----------------

    @GetMapping("/shops")
    public Result<PageResult<Shop>> shops(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.success(adminService.shops(page, size));
    }

    @PutMapping("/shops/{id}/status")
    public Result<Void> updateShopStatus(@PathVariable Long id,
                                         @RequestParam String status) {
        adminService.updateShopStatus(id, status);
        return Result.success();
    }
}
