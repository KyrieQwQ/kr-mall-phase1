package com.kr.mall.repository;

import com.kr.mall.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * 商品数据访问层。
 * <p>
 * 买家端列表由 Specification 动态拼装（分类、品牌、价格区间、关键字、规格命中集合），
 * 后台列表则用固定的 findByShopId / findAll。
 * <p>
 * 真正的防超卖发生在 SKU 上（见 ProductSkuRepository）；
 * 这里的聚合库存只做展示同步，用同一条 UPDATE 保证「判断 + 扣减」原子完成，不会扣成负数。
 */
public interface ProductRepository extends JpaRepository<Product, Long>,
        JpaSpecificationExecutor<Product> {

    /** 扣减商品聚合库存（展示用，不承担防超卖） */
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

    /** 支付成功后累加销量，供「销量优先」排序使用 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Product p set p.sales = p.sales + :quantity where p.id = :productId")
    int increaseSales(@Param("productId") Long productId, @Param("quantity") int quantity);

    /** 商家后台：本店商品分页 */
    Page<Product> findByShopId(Long shopId, Pageable pageable);

    /** 分类下的商品数（分类删除保护、分类树计数用） */
    long countByCategoryId(Long categoryId);

    /** 品牌下的商品数（品牌删除保护用） */
    long countByBrandId(Long brandId);

    /** 按分类聚合商品数：一次查询取回所有分类的计数，避免逐条 count 的 N+1 */
    @Query("select p.categoryId as categoryId, count(p) as total from Product p "
            + "where p.categoryId is not null group by p.categoryId")
    List<Object[]> countGroupByCategory();
}
