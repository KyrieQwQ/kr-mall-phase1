package com.kr.mall.repository;

import com.kr.mall.entity.ProductParam;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface ProductParamRepository extends JpaRepository<ProductParam, Long> {

    List<ProductParam> findByProductIdOrderBySortAscIdAsc(Long productId);

    /** 对比页只取标记为 comparable 的参数 */
    List<ProductParam> findByProductIdInAndComparableTrueOrderBySortAscIdAsc(Collection<Long> productIds);

    void deleteByProductId(Long productId);
}
