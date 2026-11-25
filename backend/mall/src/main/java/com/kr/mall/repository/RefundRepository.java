package com.kr.mall.repository;

import com.kr.mall.entity.Refund;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** 退款申请数据访问层。 */
public interface RefundRepository extends JpaRepository<Refund, Long> {

    Page<Refund> findByShopId(Long shopId, Pageable pageable);

    Page<Refund> findByShopIdAndStatus(Long shopId, String status, Pageable pageable);

    Page<Refund> findByStatus(String status, Pageable pageable);

    Optional<Refund> findByIdAndShopId(Long id, Long shopId);

    boolean existsByOrderIdAndStatus(Long orderId, String status);

    /** 订单列表批量装配售后信息；同一订单取最新一条 */
    List<Refund> findByOrderIdInOrderByIdDesc(List<Long> orderIds);

    /**
     * 处理退款申请：只有 PENDING 才能被处理，重复点击只会成功一次。
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Refund r set r.status = :status, r.handledAt = :handledAt, r.handleNote = :note "
            + "where r.id = :id and r.status = 'PENDING'")
    int decide(@Param("id") Long id,
               @Param("status") String status,
               @Param("handledAt") LocalDateTime handledAt,
               @Param("note") String note);

    /** 买家填写退货单号：只有已同意退货（APPROVED）才能进入已寄回 */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Refund r set r.status = 'SHIPPED', r.trackingNo = :trackingNo "
            + "where r.id = :id and r.status = 'APPROVED'")
    int markShipped(@Param("id") Long id, @Param("trackingNo") String trackingNo);

    /** 商家确认收到退货：SHIPPED → REFUNDED */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Refund r set r.status = 'REFUNDED', r.handledAt = :handledAt, r.handleNote = :note "
            + "where r.id = :id and r.status = 'SHIPPED'")
    int complete(@Param("id") Long id,
                 @Param("handledAt") LocalDateTime handledAt,
                 @Param("note") String note);
}
