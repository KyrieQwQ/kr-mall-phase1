package com.kr.mall.service;

import com.kr.mall.common.PageResult;
import com.kr.mall.dto.OrderView;
import com.kr.mall.dto.RefundBrief;
import com.kr.mall.entity.Order;
import com.kr.mall.entity.OrderItem;
import com.kr.mall.entity.Refund;
import com.kr.mall.repository.OrderItemRepository;
import com.kr.mall.repository.RefundRepository;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 订单视图装配器。
 * <p>
 * 两段式查询：先分页取订单，再用一条 {@code where order_id in (...)} 批量取明细。
 * 相比 `@OneToMany(fetch = EAGER)` 或 fetch join + 分页：
 * <ul>
 *     <li>没有 N+1：订单数 20 时只查 2 次，而不是 21 次；</li>
 *     <li>分页在数据库完成：fetch join 集合后再分页会让 Hibernate 在内存里截断，页数越大越慢。</li>
 * </ul>
 */
@Component
public class OrderViewAssembler {

    private final OrderItemRepository orderItemRepository;
    private final RefundRepository refundRepository;

    public OrderViewAssembler(OrderItemRepository orderItemRepository,
                              RefundRepository refundRepository) {
        this.orderItemRepository = orderItemRepository;
        this.refundRepository = refundRepository;
    }

    public List<OrderView> assemble(List<Order> orders) {
        if (orders == null || orders.isEmpty()) {
            return List.of();
        }
        List<Long> orderIds = orders.stream().map(Order::getId).toList();
        Map<Long, List<OrderItem>> itemsByOrder = orderItemRepository
                .findByOrderIdInOrderByIdAsc(orderIds).stream()
                .collect(Collectors.groupingBy(item -> item.getOrder().getId()));
        // 按 id 倒序返回，同一订单只保留最新一条售后记录
        Map<Long, RefundBrief> refundByOrder = refundRepository
                .findByOrderIdInOrderByIdDesc(orderIds).stream()
                .collect(Collectors.toMap(Refund::getOrderId, RefundBrief::from,
                        (latest, ignored) -> latest));

        return orders.stream()
                .map(order -> OrderView.from(order,
                        itemsByOrder.getOrDefault(order.getId(), List.of()),
                        refundByOrder.get(order.getId())))
                .toList();
    }

    /** 先批量装配当前页，再原样带上分页元数据（避免各 Service 手抄一遍 PageResult 字段） */
    public PageResult<OrderView> assemblePage(Page<Order> orders) {
        return PageResult.of(orders, assemble(orders.getContent()));
    }

    public OrderView assemble(Order order) {
        if (order == null) {
            return null;
        }
        return assemble(List.of(order)).get(0);
    }
}
