package com.kr.mall.repository;

import com.kr.mall.entity.ProductSpecValue;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface ProductSpecValueRepository extends JpaRepository<ProductSpecValue, Long> {

    List<ProductSpecValue> findByProductIdOrderByGroupIdAscSortAscIdAsc(Long productId);

    List<ProductSpecValue> findByProductIdInOrderByGroupIdAscSortAscIdAsc(Collection<Long> productIds);

    void deleteByProductId(Long productId);
}
