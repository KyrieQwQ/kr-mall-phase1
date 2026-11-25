package com.kr.mall.repository;

import com.kr.mall.entity.Brand;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BrandRepository extends JpaRepository<Brand, Long> {

    List<Brand> findByStatusOrderBySortAscIdAsc(String status);

    List<Brand> findAllByOrderBySortAscIdAsc();

    Optional<Brand> findByName(String name);

    boolean existsByNameAndIdNot(String name, Long id);
}
