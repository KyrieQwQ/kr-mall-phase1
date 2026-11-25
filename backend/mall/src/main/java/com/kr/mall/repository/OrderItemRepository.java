package com.kr.mall.repository;

import com.kr.mall.entity.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

/**
 * 订单明细数据访问层。
 * <p>
 * 订单列表采用「先分页查订单，再按 orderId 批量查明细」的两段式查询：
 * 既避免逐单查明细的 N+1，也避免 fetch join + 分页导致 Hibernate 在内存里分页。
 */
public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    /** 按订单 ID 批量查询明细，并按明细 ID 升序保持展示顺序 */
    List<OrderItem> findByOrderIdInOrderByIdAsc(Collection<Long> orderIds);

    /** 该商品是否出现在任何订单里（商品删除保护用） */
    boolean existsByProductId(Long productId);
}
