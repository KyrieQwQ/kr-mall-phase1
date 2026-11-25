package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.common.PageResult;
import com.kr.mall.common.Paging;
import com.kr.mall.dto.OrderView;
import com.kr.mall.entity.Order;
import com.kr.mall.entity.OrderItem;
import com.kr.mall.entity.OrderStatus;
import com.kr.mall.repository.OrderRepository;
import com.kr.mall.repository.OrderItemRepository;
import com.kr.mall.repository.ProductRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 用户订单服务：支付、取消、分页查询。
 * <p>
 * 状态变更一律「先给出友好提示，再用条件 UPDATE 兜底并发」：
 * 条件 UPDATE 返回 0 说明状态已被其他请求改掉，统一返回 409 让前端刷新。
 */
@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderCancellationService cancellationService;
    private final OrderViewAssembler orderViewAssembler;

    public OrderService(OrderRepository orderRepository,
                        ProductRepository productRepository,
                        OrderItemRepository orderItemRepository,
                        OrderCancellationService cancellationService,
                        OrderViewAssembler orderViewAssembler) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.orderItemRepository = orderItemRepository;
        this.cancellationService = cancellationService;
        this.orderViewAssembler = orderViewAssembler;
    }

    /** 模拟支付：PENDING -> PAID */
    @Transactional
    public void pay(Long userId, Long orderId) {
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new BusinessException(403, "订单不存在或无权访问"));
        OrderStatuses.requireTransition(order.getStatus(), OrderStatus.PAID, "支付");

        // 先把明细读出来：后面的条件 UPDATE 带 clearAutomatically，会清掉持久化上下文，
        // 那时再碰 order.getItems() 就是 no Session 的懒加载异常
        List<OrderItem> items = orderItemRepository.findByOrderIdInOrderByIdAsc(List.of(orderId));

        int rows = orderRepository.transitionForUser(
                orderId, userId, OrderStatus.PAID, Set.of(OrderStatus.PENDING));
        OrderStatuses.ensureTransitioned(rows);

        // 支付成功才计销量：下单未付款被取消的订单不应影响「销量优先」排序
        Map<Long, Integer> quantityByProduct = new HashMap<>();
        for (OrderItem item : items) {
            quantityByProduct.merge(item.getProductId(), item.getQuantity(), Integer::sum);
        }
        quantityByProduct.forEach(productRepository::increaseSales);
    }

    /** 取消订单：仅 PENDING -> CANCELLED，回补库存并退回优惠券 */
    @Transactional
    public OrderView cancel(Long userId, Long orderId) {
        Order cancelled = cancellationService.cancelForUser(orderId, userId);
        return orderViewAssembler.assemble(cancelled);
    }

    /** 当前用户的订单分页列表，可按状态筛选 */
    @Transactional(readOnly = true)
    public PageResult<OrderView> pageForUser(Long userId, String status, int page, int size) {
        Pageable pageable = Paging.of(page, size);
        Page<Order> orders;
        if (status == null || status.isBlank()) {
            orders = orderRepository.findByUserId(userId, pageable);
        } else {
            orders = orderRepository.findByUserIdAndStatus(userId, OrderStatuses.parse(status), pageable);
        }
        return orderViewAssembler.assemblePage(orders);
    }
}
