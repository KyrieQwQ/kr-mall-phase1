package com.kr.mall.repository;

import com.kr.mall.entity.OrderStatus;
import com.kr.mall.entity.UserCoupon;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 用户领券记录数据访问层。
 * <p>
 * 核销/退券都使用条件 UPDATE：
 * <ul>
 *     <li>{@link #markUsed}：只有 UNUSED 才能变成 USED，两个并发结算不可能同时用掉同一张券；</li>
 *     <li>{@link #returnIfBatchCancelled}：在一条 UPDATE 里判断「该批次是否还有未取消订单」，
 *         避免并发取消时两个事务都看不到对方的提交，导致券永远卡在 USED。</li>
 * </ul>
 */
public interface UserCouponRepository extends JpaRepository<UserCoupon, Long> {

    List<UserCoupon> findByUserIdAndStatusAndExpireTimeAfter(Long userId, String status, LocalDateTime now);

    boolean existsByUserIdAndCouponId(Long userId, Long couponId);

    /** 当前用户已领取的券模板 ID，领券中心一次性标注 claimed，避免逐条查询 */
    @Query("select uc.couponId from UserCoupon uc where uc.userId = :userId")
    List<Long> findCouponIdsByUserId(@Param("userId") Long userId);

    /**
     * 以排他锁读取券记录（SELECT ... FOR UPDATE）。
     * <p>
     * 取消订单时先锁券、再改订单状态，避免「两个事务各锁一笔订单、又互相等对方订单锁」
     * 造成的死锁；同时把同一批次的退券判断串行化。
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select uc from UserCoupon uc where uc.id = :id")
    Optional<UserCoupon> findByIdForUpdate(@Param("id") Long id);

    /**
     * 核销：仅当券属于该用户、且仍为 UNUSED 时才改为 USED。
     *
     * @return 1 核销成功；0 表示券不存在、不属于该用户或已被使用
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update UserCoupon uc set uc.status = 'USED' "
            + "where uc.id = :id and uc.userId = :userId and uc.status = 'UNUSED'")
    int markUsed(@Param("id") Long id, @Param("userId") Long userId);

    /**
     * 整批订单都已终止（取消或退款）后释放优惠券。
     * <p>
     * 用一个条件 UPDATE + NOT EXISTS 子查询完成，不依赖应用层「先 count 再判断」，
     * 并发取消/退款同一批次的多笔订单时由数据库行锁串行化，最终一定会有一方看到「全部终止」。
     *
     * @return 1 表示本次调用把券退回；0 表示不满足条件（仍有进行中订单或券状态不对）
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update UserCoupon uc set uc.status = 'UNUSED' "
            + "where uc.id = :id and uc.status = 'USED' "
            + "and not exists (select o.id from Order o "
            + "                where o.checkoutNo = :checkoutNo and o.userId = :userId "
            + "                and o.status not in :terminalStatuses)")
    int returnIfBatchTerminated(@Param("id") Long id,
                                @Param("userId") Long userId,
                                @Param("checkoutNo") String checkoutNo,
                                @Param("terminalStatuses") Collection<OrderStatus> terminalStatuses);
}
