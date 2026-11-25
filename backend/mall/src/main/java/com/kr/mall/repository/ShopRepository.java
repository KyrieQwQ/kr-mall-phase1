package com.kr.mall.repository;

import com.kr.mall.entity.Shop;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 店铺数据访问层。
 */
public interface ShopRepository extends JpaRepository<Shop, Long> {
}
