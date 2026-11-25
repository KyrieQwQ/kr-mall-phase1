package com.kr.mall.repository;

import com.kr.mall.entity.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    Optional<CartItem> findByIdAndUserId(Long id, Long userId);

    Optional<CartItem> findByUserIdAndProductId(Long userId, Long productId);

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
