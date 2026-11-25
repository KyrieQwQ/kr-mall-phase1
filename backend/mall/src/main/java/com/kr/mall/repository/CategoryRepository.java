package com.kr.mall.repository;

import com.kr.mall.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 分类数据访问层。
 * <p>
 * 注意：前台分类列表必须只返回平台公共分类（shopId 为 null），
 * 否则会把商家的私有分类泄露给所有访客。
 */
public interface CategoryRepository extends JpaRepository<Category, Long> {

    /** 平台公共分类（前台可见） */
    List<Category> findByShopIdIsNullOrderByIdAsc();

    /** 平台公共分类 + 当前商家的私有分类（商家后台可见） */
    List<Category> findByShopIdIsNullOrShopIdOrderByIdAsc(Long shopId);
}
