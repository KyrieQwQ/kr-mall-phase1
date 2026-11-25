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
 * 库存扣减是本项目并发安全的核心：
 * <ul>
 *     <li>「判断库存是否充足」和「扣减」必须在同一条 UPDATE 里完成，
 *         由数据库行锁保证不会出现两个请求都判断为充足、然后各扣一次的超卖；</li>
 *     <li>乐观锁版本号同步 +1，后台上架/改库存时如果读到旧版本，会在提交时被拒绝，
 *         不会把并发下单扣掉的库存又覆盖回去。</li>
 * </ul>
 */
public interface ProductRepository extends JpaRepository<Product, Long> {

    /**
     * 原子扣减库存。
     * <p>
     * WHERE stock &gt;= :quantity 是防超卖的关键；返回 0 表示库存不足、商品已下架或不存在。
     * <p>
     * flushAutomatically：先把挂起的实体变更刷盘（例如优惠券核销），保证语义顺序；
     * clearAutomatically：清空持久化上下文，避免后续读到扣减前的旧快照。
     * 因此调用方必须在扣减**之前**把需要的商品字段（名称/价格/图片）复制出来。
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Product p set p.stock = p.stock - :quantity, p.version = p.version + 1 "
            + "where p.id = :productId and p.stock >= :quantity and p.active = true")
    int deductStock(@Param("productId") Long productId, @Param("quantity") int quantity);

    /**
     * 回补库存（取消订单时用）。
     * <p>
     * 必须是加法而不是「读出来再写回去」，否则并发取消/并发下单会互相覆盖。
     * 幂等由调用方保证：只有状态成功迁移为 CANCELLED 的那一次才会调用本方法。
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Product p set p.stock = p.stock + :quantity, p.version = p.version + 1 "
            + "where p.id = :productId")
    int restoreStock(@Param("productId") Long productId, @Param("quantity") int quantity);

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
