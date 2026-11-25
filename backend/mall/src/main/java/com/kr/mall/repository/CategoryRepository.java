package com.kr.mall.repository;

import com.kr.mall.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * 分类数据访问层。
 * <p>
 * 两级结构：parentId 为空是一级（频道），否则是二级。
 */
public interface CategoryRepository extends JpaRepository<Category, Long> {

    /** 一级分类，按排序值升序 */
    List<Category> findByParentIdIsNullOrderBySortAscIdAsc();

    /** 某个一级分类下的二级分类 */
    List<Category> findByParentIdOrderBySortAscIdAsc(Long parentId);

    Optional<Category> findBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, Long id);

    long countByParentId(Long parentId);
}
