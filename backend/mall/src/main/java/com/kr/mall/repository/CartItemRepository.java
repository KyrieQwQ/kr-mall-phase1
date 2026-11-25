package com.kr.mall.repository;

import com.kr.mall.entity.CartItem;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 购物车数据访问层。
 * <p>
 * 数量累加用原子 UPDATE，而不是「读出来 + 写回去」：
 * 用户快速连点两次加购时，两次请求都能正确累加，不会互相覆盖。
 */
public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    List<CartItem> findByUserIdOrderByIdAsc(Long userId);

    /**
     * 结算时读取购物车：对行加排他锁。
     * <p>
     * 不加锁时，两个不同 X-Request-Id 的并发结算会读到同一批条目，库存够就各下一单，
     * 幂等键不同，拦不住。加锁后第二笔会等第一笔提交，再读到空车直接 400。
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CartItem c where c.userId = :userId order by c.id asc")
    List<CartItem> findByUserIdForUpdate(@Param("userId") Long userId);

    /** 只删本次结算读到的那几条：并发新加购的条目不能被一起清掉 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from CartItem c where c.id in :ids")
    int deleteByIds(@Param("ids") Collection<Long> ids);

    Optional<CartItem> findByIdAndUserId(Long id, Long userId);

    Optional<CartItem> findByUserIdAndSkuId(Long userId, Long skuId);

    /**
     * 原子累加数量。
     *
     * @return 0 表示条目不存在或累加后超过上限
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update CartItem c set c.quantity = c.quantity + :delta "
            + "where c.id = :id and c.quantity + :delta <= :maxQuantity")
    int incrementQuantity(@Param("id") Long id,
                          @Param("delta") int delta,
                          @Param("maxQuantity") int maxQuantity);

    /** 下单成功后清空购物车：一条 DELETE，避免逐条加载再删除 */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from CartItem c where c.userId = :userId")
    int deleteAllByUserId(@Param("userId") Long userId);
}
