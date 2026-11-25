package com.kr.mall.repository;

import com.kr.mall.entity.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/** 商品评价数据访问层。 */
public interface ReviewRepository extends JpaRepository<Review, Long> {

    /** 某商品的评价分页查询（公开可读） */
    Page<Review> findByProductId(Long productId, Pageable pageable);

    /** 同一用户在同一订单中对同一商品是否已经评价过 */
    boolean existsByUserIdAndOrderIdAndProductId(Long userId, Long orderId, Long productId);

    /** 商品评价聚合：每行 [0]=评价数(Long)，[1]=平均分(Double，无评价时为 null) */
    @Query("select count(r), avg(r.rating) from Review r where r.productId = :productId")
    List<Object[]> statsByProductId(@Param("productId") Long productId);
}
