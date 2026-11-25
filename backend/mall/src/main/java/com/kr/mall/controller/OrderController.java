package com.kr.mall.controller;

import com.kr.mall.common.AuthContext;
import com.kr.mall.common.PageResult;
import com.kr.mall.common.Result;
import com.kr.mall.dto.CheckoutRequest;
import com.kr.mall.dto.CheckoutResult;
import com.kr.mall.dto.OrderView;
import com.kr.mall.dto.RefundRequest;
import com.kr.mall.dto.ReturnShipRequest;
import com.kr.mall.service.OrderCheckoutService;
import com.kr.mall.service.OrderService;
import com.kr.mall.service.RefundService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 订单接口：结算、模拟支付、取消、我的订单。
 * <p>
 * 所有业务逻辑都在 Service 层，Controller 只负责参数入口与身份读取。
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderCheckoutService checkoutService;
    private final OrderService orderService;
    private final RefundService refundService;

    public OrderController(OrderCheckoutService checkoutService,
                           OrderService orderService,
                           RefundService refundService) {
        this.checkoutService = checkoutService;
        this.orderService = orderService;
        this.refundService = refundService;
    }

    /**
     * 下单结算：按店铺自动拆单，返回本批次生成的全部订单。
     *
     * @param requestId 幂等标识，同一标识重复提交只会生成一批订单
     */
    @PostMapping("/checkout")
    public Result<CheckoutResult> checkout(
            @Valid @RequestBody CheckoutRequest body,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            HttpServletRequest request) {
        return Result.success(checkoutService.checkout(
                AuthContext.userId(request), requestId, body));
    }

    /** 模拟支付：PENDING -> PAID */
    @PostMapping("/pay/{orderId}")
    public Result<Void> pay(@PathVariable Long orderId, HttpServletRequest request) {
        orderService.pay(AuthContext.userId(request), orderId);
        return Result.success();
    }

    /** 取消订单：仅未支付可取消，回补库存并退回优惠券 */
    @PostMapping("/{orderId}/cancel")
    public Result<OrderView> cancel(@PathVariable Long orderId, HttpServletRequest request) {
        return Result.success(orderService.cancel(AuthContext.userId(request), orderId));
    }

    /** 申请退款：仅已支付且未发货的订单 */
    @PostMapping("/{orderId}/refund")
    public Result<Void> refund(@PathVariable Long orderId,
                               @Valid @RequestBody RefundRequest body,
                               HttpServletRequest request) {
        refundService.apply(AuthContext.userId(request), orderId, body.reason());
        return Result.success();
    }

    /** 退货：商家同意后填写退货物流单号 */
    @PutMapping("/{orderId}/return-ship")
    public Result<Void> returnShip(@PathVariable Long orderId,
                                   @Valid @RequestBody ReturnShipRequest body,
                                   HttpServletRequest request) {
        refundService.markReturnShipped(
                AuthContext.userId(request), orderId, body.trackingNo());
        return Result.success();
    }

    /** 我的订单：分页 + 可选状态筛选 */
    @GetMapping
    public Result<PageResult<OrderView>> myOrders(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request) {
        return Result.success(orderService.pageForUser(
                AuthContext.userId(request), status, page, size));
    }
}
