package com.kr.mall.repository;

import com.kr.mall.entity.ProductSku;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

/**
 * SKU 数据访问层。
 * <p>
 * 库存扣减与回补从商品级迁到这里：防超卖必须落在真正被买的 SKU 上，
 * 否则同商品不同规格会互相扣错库存。
 */
public interface ProductSkuRepository extends JpaRepository<ProductSku, Long> {

    List<ProductSku> findByProductIdOrderByIdAsc(Long productId);

    List<ProductSku> findByProductIdInOrderByIdAsc(Collection<Long> productIds);

    long countByProductIdAndActiveTrue(Long productId);

    /**
     * 原子扣减 SKU 库存。
     * <p>
     * WHERE stock &gt;= :quantity 是防超卖的关键，返回 0 表示库存不足、SKU 已停用或不存在。
     * 与蓝本一致：flushAutomatically 保证挂起的变更先落盘，clearAutomatically 避免后续读到旧快照，
     * 因此调用方必须在扣减**之前**把需要的字段复制成局部变量。
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update ProductSku s set s.stock = s.stock - :quantity, s.version = s.version + 1 "
            + "where s.id = :skuId and s.stock >= :quantity and s.active = true")
    int deductStock(@Param("skuId") Long skuId, @Param("quantity") int quantity);

    /** 回补 SKU 库存，必须是加法而不是读改写 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update ProductSku s set s.stock = s.stock + :quantity, s.version = s.version + 1 "
            + "where s.id = :skuId")
    int restoreStock(@Param("skuId") Long skuId, @Param("quantity") int quantity);

    /**
     * 聚合可售 SKU 的价格区间与总库存，供商品列表展示与排序。
     * <p>
     * 返回 [minPrice, maxPrice, totalStock]；没有可售 SKU 时三项都是 0。
     */
    @Query("select coalesce(min(s.price), 0), coalesce(max(s.price), 0), coalesce(sum(s.stock), 0) "
            + "from ProductSku s where s.productId = :productId and s.active = true")
    Object[] aggregate(@Param("productId") Long productId);
}
