package com.kr.mall.repository;

import com.kr.mall.entity.ProductSpecGroup;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductSpecGroupRepository extends JpaRepository<ProductSpecGroup, Long> {

    List<ProductSpecGroup> findByProductIdOrderBySortAscIdAsc(Long productId);

    void deleteByProductId(Long productId);
}
