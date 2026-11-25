package com.kr.mall.repository;

import com.kr.mall.entity.Order;
import com.kr.mall.entity.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 订单数据访问层。
 * <p>
 * 状态迁移统一用「条件 UPDATE」完成：把「当前状态是否允许迁移」和「写入新状态」合并成一条语句，
 * 由数据库行锁保证并发下只有一个请求成功。这样取消订单时不会因为并发而重复回补库存。
 * <p>
 * 所有列表查询都返回 Page，禁止把用户/店铺/平台的订单一次性全量加载到内存。
 */
public interface OrderRepository extends JpaRepository<Order, Long> {

    // ---------------- 用户维度 ----------------

    Page<Order> findByUserId(Long userId, Pageable pageable);

    Page<Order> findByUserIdAndStatus(Long userId, OrderStatus status, Pageable pageable);

    Optional<Order> findByIdAndUserId(Long id, Long userId);

    /** 幂等重放：返回同一结算批次拆出的全部订单 */
    List<Order> findByUserIdAndCheckoutNoOrderByIdAsc(Long userId, String checkoutNo);

    /** 可评价订单投影：不加载订单明细，一条查询完成状态过滤、商品匹配与已评价排除 */
    interface ReviewableOrderRow {
        Long getOrderId();

        LocalDateTime getCreatedAt();

        String getProductName();
    }

    @Query("""
            select o.id as orderId, o.createdAt as createdAt, i.productName as productName
            from Order o join o.items i
            where o.userId = :userId and i.productId = :productId
              and o.status in :statuses
              and not exists (select r.id from Review r
                              where r.userId = :userId and r.orderId = o.id and r.productId = :productId)
            order by o.createdAt desc
            """)
    List<ReviewableOrderRow> findReviewableOrders(@Param("userId") Long userId,
                                                  @Param("productId") Long productId,
                                                  @Param("statuses") Collection<OrderStatus> statuses);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Order o set o.status = :target "
            + "where o.id = :id and o.userId = :userId and o.status in :from")
    int transitionForUser(@Param("id") Long id,
                          @Param("userId") Long userId,
                          @Param("target") OrderStatus target,
                          @Param("from") Collection<OrderStatus> from);

    // ---------------- 商家维度 ----------------

    Page<Order> findByShopId(Long shopId, Pageable pageable);

    Page<Order> findByShopIdAndStatus(Long shopId, OrderStatus status, Pageable pageable);

    Optional<Order> findByIdAndShopId(Long id, Long shopId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Order o set o.status = :target "
            + "where o.id = :id and o.shopId = :shopId and o.status in :from")
    int transitionForShop(@Param("id") Long id,
                          @Param("shopId") Long shopId,
                          @Param("target") OrderStatus target,
                          @Param("from") Collection<OrderStatus> from);

    /** 商家仪表盘：本店订单总数 */
    @Query("select count(o) from Order o where o.shopId = :shopId")
    long countByShopId(@Param("shopId") Long shopId);

    /** 商家仪表盘：本店累计销售额（数据库聚合，不在内存里遍历订单） */
    @Query("select coalesce(sum(o.totalAmount), 0) from Order o "
            + "where o.shopId = :shopId and o.status in :statuses")
    BigDecimal sumAmountByShopIdAndStatusIn(@Param("shopId") Long shopId,
                                            @Param("statuses") Collection<OrderStatus> statuses);

    // ---------------- 平台维度 ----------------

    Page<Order> findByStatus(OrderStatus status, Pageable pageable);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Order o set o.status = :target where o.id = :id and o.status in :from")
    int transitionAny(@Param("id") Long id,
                      @Param("target") OrderStatus target,
                      @Param("from") Collection<OrderStatus> from);

    // ---------------- 超时关单 ----------------

    /** 只取一页，防止积压时一次加载过多订单把内存打满（调用方不使用总数，返回 List 免去多余 count） */
    List<Order> findByStatusAndCreatedAtBefore(OrderStatus status, LocalDateTime before, Pageable pageable);
}
