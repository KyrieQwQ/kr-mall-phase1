package com.kr.mall.repository;

import com.kr.mall.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * 商品数据访问层。
 * <p>
 * 真正的防超卖发生在 SKU 上（见 ProductSkuRepository）；
 * 这里的聚合库存只做展示同步，用同一条 UPDATE 保证「判断 + 扣减」原子完成，不会扣成负数。
  */
public interface ProductRepository extends JpaRepository<Product, Long> {

    /**
     * 扣减商品聚合库存（展示用，不承担防超卖）。
     * <p>
     * 真正的防超卖在 ProductSkuRepository.deductStock；这里只是把总库存同步减掉，
     * 之所以允许钳到 0 而不报错，是因为聚合库存只用于展示与「是否还有货」的判断。
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Product p set p.totalStock = "
            + "case when p.totalStock >= :quantity then p.totalStock - :quantity else 0 end, "
            + "p.version = p.version + 1 where p.id = :productId")
    int decreaseTotalStock(@Param("productId") Long productId, @Param("quantity") int quantity);

    /** 回补商品聚合库存（取消订单、退款时用），必须是加法而不是读改写 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Product p set p.totalStock = p.totalStock + :quantity, p.version = p.version + 1 "
            + "where p.id = :productId")
    int increaseTotalStock(@Param("productId") Long productId, @Param("quantity") int quantity);

    /**
     * 前台商品分页查询（只查上架商品）。
     * <p>
     * categoryId / keyword 都允许为空；用参数化查询而不是字符串拼接，避免 SQL 注入。
     */
    @Query("""
            select p from Product p
            where p.active = true
              and (:categoryId is null or p.categoryId = :categoryId)
              and (:keyword is null or lower(p.name) like lower(concat('%', :keyword, '%')))
            """)
    Page<Product> searchActive(@Param("categoryId") Long categoryId,
                               @Param("keyword") String keyword,
                               Pageable pageable);

    /** 商家后台：本店商品分页 */
    Page<Product> findByShopId(Long shopId, Pageable pageable);

    /** 分类下的商品数（后台分类列表用） */
    long countByCategoryId(Long categoryId);

    /** 按分类聚合商品数：一次查询取回所有分类的计数，避免逐条 count 的 N+1 */
    @Query("select p.categoryId as categoryId, count(p) as total from Product p "
            + "where p.categoryId is not null group by p.categoryId")
    List<Object[]> countGroupByCategory();

    /** 删除分类前把关联商品的 category_id 置空，避免出现悬空引用；同步版本号以便乐观锁发现冲突 */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Product p set p.categoryId = null, p.version = p.version + 1 "
            + "where p.categoryId = :categoryId")
    int clearCategory(@Param("categoryId") Long categoryId);
}
