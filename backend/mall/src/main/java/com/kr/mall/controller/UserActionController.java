package com.kr.mall.controller;

import com.kr.mall.common.AuthContext;
import com.kr.mall.common.PageResult;
import com.kr.mall.common.Result;
import com.kr.mall.dto.AddressRequest;
import com.kr.mall.dto.CouponCenterView;
import com.kr.mall.dto.NotificationView;
import com.kr.mall.dto.ReviewRequest;
import com.kr.mall.dto.ReviewView;
import com.kr.mall.dto.ReviewableOrderView;
import com.kr.mall.dto.UserCouponView;
import com.kr.mall.entity.Address;
import com.kr.mall.service.AddressService;
import com.kr.mall.service.CouponService;
import com.kr.mall.service.NotificationService;
import com.kr.mall.service.ReviewService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户动作接口：收货地址、领券中心、商品评价。
 * <p>
 * 除「商品评价列表」公开可读外，其余接口都需要登录（由 JwtInterceptor 校验）。
 */
@RestController
@RequestMapping("/api/user-actions")
public class UserActionController {

    private final AddressService addressService;
    private final CouponService couponService;
    private final ReviewService reviewService;
    private final NotificationService notificationService;

    public UserActionController(AddressService addressService,
                                CouponService couponService,
                                ReviewService reviewService,
                                NotificationService notificationService) {
        this.addressService = addressService;
        this.couponService = couponService;
        this.reviewService = reviewService;
        this.notificationService = notificationService;
    }

    // ---------------- 收货地址 ----------------

    @GetMapping("/addresses")
    public Result<List<Address>> addresses(HttpServletRequest request) {
        return Result.success(addressService.list(AuthContext.userId(request)));
    }

    @PostMapping("/addresses")
    public Result<Address> addAddress(@Valid @RequestBody AddressRequest body,
                                      HttpServletRequest request) {
        return Result.success(addressService.add(AuthContext.userId(request), body));
    }

    @PutMapping("/addresses/{id}")
    public Result<Address> updateAddress(@PathVariable Long id,
                                         @Valid @RequestBody AddressRequest body,
                                         HttpServletRequest request) {
        return Result.success(addressService.update(AuthContext.userId(request), id, body));
    }

    @DeleteMapping("/addresses/{id}")
    public Result<Void> deleteAddress(@PathVariable Long id, HttpServletRequest request) {
        addressService.delete(AuthContext.userId(request), id);
        return Result.success();
    }

    // ---------------- 优惠券 ----------------

    @GetMapping("/coupons/center")
    public Result<List<CouponCenterView>> couponCenter(HttpServletRequest request) {
        return Result.success(couponService.center(AuthContext.userId(request)));
    }

    @PostMapping("/coupons/{couponId}/claim")
    public Result<Void> claimCoupon(@PathVariable Long couponId, HttpServletRequest request) {
        couponService.claim(AuthContext.userId(request), couponId);
        return Result.success();
    }

    @GetMapping("/coupons/my")
    public Result<List<UserCouponView>> myCoupons(HttpServletRequest request) {
        return Result.success(couponService.myCoupons(AuthContext.userId(request)));
    }

    // ---------------- 商品评价 ----------------

    /** 公开接口：未登录也可读 */
    @GetMapping("/reviews/{productId}")
    public Result<PageResult<ReviewView>> reviews(@PathVariable Long productId,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        return Result.success(reviewService.list(productId, page, size));
    }

    /** 当前用户对某商品的可评价订单；需要登录 */
    @GetMapping("/reviews/orders")
    public Result<List<ReviewableOrderView>> reviewableOrders(@RequestParam Long productId,
                                                              HttpServletRequest request) {
        return Result.success(reviewService.reviewableOrders(
                AuthContext.userId(request), productId));
    }

    @PostMapping("/reviews")
    public Result<Void> addReview(@Valid @RequestBody ReviewRequest body,
                                  HttpServletRequest request) {
        reviewService.add(AuthContext.userId(request), body);
        return Result.success();
    }

    // ---------------- 站内通知 ----------------

    @GetMapping("/notifications")
    public Result<PageResult<NotificationView>> notifications(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request) {
        return Result.success(notificationService.page(
                AuthContext.userId(request), page, size));
    }

    @GetMapping("/notifications/unread-count")
    public Result<Long> unreadCount(HttpServletRequest request) {
        return Result.success(notificationService.unreadCount(AuthContext.userId(request)));
    }

    @PutMapping("/notifications/{id}/read")
    public Result<Void> markNotificationRead(@PathVariable Long id, HttpServletRequest request) {
        notificationService.markRead(AuthContext.userId(request), id);
        return Result.success();
    }

    @PutMapping("/notifications/read-all")
    public Result<Void> markAllNotificationsRead(HttpServletRequest request) {
        notificationService.markAllRead(AuthContext.userId(request));
        return Result.success();
    }
}
