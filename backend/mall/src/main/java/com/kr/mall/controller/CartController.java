package com.kr.mall.controller;

import com.kr.mall.common.AuthContext;
import com.kr.mall.common.Result;
import com.kr.mall.dto.CartItemRequest;
import com.kr.mall.dto.CartItemView;
import com.kr.mall.dto.QuantityRequest;
import com.kr.mall.service.CartService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 购物车接口。
 * <p>
 * 列表一次返回商品快照，前端不再为每条明细请求一次商品详情。
 */
@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public Result<List<CartItemView>> list(HttpServletRequest request) {
        return Result.success(cartService.list(AuthContext.userId(request)));
    }

    @PostMapping
    public Result<Void> add(@Valid @RequestBody CartItemRequest body, HttpServletRequest request) {
        cartService.add(AuthContext.userId(request), body);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> updateQuantity(@PathVariable Long id,
                                       @Valid @RequestBody QuantityRequest body,
                                       HttpServletRequest request) {
        cartService.updateQuantity(AuthContext.userId(request), id, body.quantity());
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> remove(@PathVariable Long id, HttpServletRequest request) {
        cartService.remove(AuthContext.userId(request), id);
        return Result.success();
    }

    /** 清空购物车 */
    @DeleteMapping
    public Result<Void> clear(HttpServletRequest request) {
        cartService.clear(AuthContext.userId(request));
        return Result.success();
    }
}
