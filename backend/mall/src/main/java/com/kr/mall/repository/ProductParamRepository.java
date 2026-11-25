package com.kr.mall.repository;

import com.kr.mall.entity.ProductParam;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ProductParamRepository extends JpaRepository<ProductParam, Long> {

    List<ProductParam> findByProductIdOrderBySortAscIdAsc(Long productId);

    /** 对比页只取标记为 comparable 的参数 */
    List<ProductParam> findByProductIdInAndComparableTrueOrderBySortAscIdAsc(Collection<Long> productIds);

    /**
     * 删除商品的全部参数。
     * <p>
     * 必须用 @Modifying 的批量 DELETE 立即执行：派生删除会先 SELECT 再把 remove 排到 flush，
     * 而参数是 IDENTITY 主键、persist 时立即 INSERT，先插后删会撞 uk_params_product_name。
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ProductParam p where p.productId = :productId")
    int deleteByProductIdNow(@Param("productId") Long productId);
}
