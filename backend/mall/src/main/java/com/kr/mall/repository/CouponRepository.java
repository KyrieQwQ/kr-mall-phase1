package com.kr.mall.repository;

import com.kr.mall.entity.Coupon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * 优惠券模板数据访问层。
 * <p>
 * 领券的库存扣减必须是一条带条件的 UPDATE：
 * 「remain_count > 0」和「remain_count = remain_count - 1」在同一语句里完成，
 * 并发下不会超发，也不会出现「读到的剩余量是 1，两个人各减一次变成 -1」。
 */
public interface CouponRepository extends JpaRepository<Coupon, Long> {

    List<Coupon> findAllByOrderByIdAsc();

    /**
     * 原子领取一张券。
     *
     * @return 1 成功；0 表示已抢光或券不存在
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Coupon c set c.remainCount = c.remainCount - 1 "
            + "where c.id = :id and c.remainCount > 0")
    int claimOne(@Param("id") Long id);
}
