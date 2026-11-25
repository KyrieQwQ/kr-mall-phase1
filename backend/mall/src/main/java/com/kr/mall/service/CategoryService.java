package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.dto.CategoryRequest;
import com.kr.mall.dto.CategoryTreeView;
import com.kr.mall.entity.Category;
import com.kr.mall.repository.CategoryRepository;
import com.kr.mall.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 分类服务：两级树、频道 slug 解析、后台维护。
 * <p>
 * 规则：
 * <ul>
 *     <li>只有两级：一级是频道，二级是商品挂载点，商品不能挂在一级分类上；</li>
 *     <li>slug 全局唯一，是 URL 的稳定标识，不随改名变化；</li>
 *     <li>删除前必须保证没有子分类、没有商品引用。</li>
 * </ul>
 */
@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public CategoryService(CategoryRepository categoryRepository,
                           ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    /** 完整分类树，商品数按分类汇总 */
    @Transactional(readOnly = true)
    public List<CategoryTreeView> tree() {
        List<Category> all = categoryRepository.findAll();
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : productRepository.countGroupByCategory()) {
            counts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }

        Map<Long, List<Category>> childrenByParent = new LinkedHashMap<>();
        List<Category> roots = new ArrayList<>();
        for (Category category : all) {
            if (category.getParentId() == null) {
                roots.add(category);
            } else {
                childrenByParent.computeIfAbsent(category.getParentId(), key -> new ArrayList<>())
                        .add(category);
            }
        }
        roots.sort((a, b) -> compare(a.getSort(), b.getSort(), a.getId(), b.getId()));

        List<CategoryTreeView> result = new ArrayList<>(roots.size());
        for (Category root : roots) {
            List<Category> children = childrenByParent.getOrDefault(root.getId(), List.of());
            children.sort((a, b) -> compare(a.getSort(), b.getSort(), a.getId(), b.getId()));

            long total = counts.getOrDefault(root.getId(), 0L);
            List<CategoryTreeView> childViews = new ArrayList<>(children.size());
            for (Category child : children) {
                long childCount = counts.getOrDefault(child.getId(), 0L);
                total += childCount;
                childViews.add(new CategoryTreeView(child.getId(), child.getName(), child.getSlug(),
                        child.getIcon(), child.getImage(), child.getSort(), childCount, List.of()));
            }
            result.add(new CategoryTreeView(root.getId(), root.getName(), root.getSlug(),
                    root.getIcon(), root.getImage(), root.getSort(), total, childViews));
        }
        return result;
    }

    /** 按 slug 找分类；找不到返回 null，由调用方决定回退策略 */
    @Transactional(readOnly = true)
    public Category findBySlug(String slug) {
        return slug == null || slug.isBlank() ? null : categoryRepository.findBySlug(slug).orElse(null);
    }

    // ---------------- 后台维护 ----------------

    @Transactional
    public Category create(CategoryRequest request) {
        validateParent(request.parentId(), null);
        validateSlug(request.slug(), null);
        Category category = new Category();
        apply(category, request);
        return categoryRepository.save(category);
    }

    @Transactional
    public Category update(Long categoryId, CategoryRequest request) {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new BusinessException(404, "分类不存在"));
        validateParent(request.parentId(), categoryId);
        validateSlug(request.slug(), categoryId);
        // 已有商品挂载的分类不能改成二级分类，否则商品会出现在一个没有频道页的层级
        if (request.parentId() != null && productRepository.countByCategoryId(categoryId) > 0) {
            throw new BusinessException(409, "该分类下已有商品，不能改为二级分类");
        }
        // 有子分类的一级分类也不能被挂到别处：树只渲染两层，它的子分类会从导航里消失
        if (request.parentId() != null && categoryRepository.countByParentId(categoryId) > 0) {
            throw new BusinessException(409, "该分类下还有子分类，不能挂到其他分类下");
        }
        apply(category, request);
        return category;
    }

    @Transactional
    public void delete(Long categoryId) {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new BusinessException(404, "分类不存在"));
        if (categoryRepository.countByParentId(categoryId) > 0) {
            throw new BusinessException(409, "请先删除该分类下的子分类");
        }
        if (productRepository.countByCategoryId(categoryId) > 0) {
            throw new BusinessException(409, "该分类下还有商品，不能删除");
        }
        categoryRepository.delete(category);
    }

    /** 只有两级：父分类必须存在且本身是一级分类 */
    private void validateParent(Long parentId, Long selfId) {
        if (parentId == null) {
            return;
        }
        if (Objects.equals(parentId, selfId)) {
            throw new BusinessException(400, "分类不能挂在自己下面");
        }
        Category parent = categoryRepository.findById(parentId)
                .orElseThrow(() -> new BusinessException(400, "上级分类不存在"));
        if (parent.getParentId() != null) {
            throw new BusinessException(400, "最多支持两级分类");
        }
    }

    private void validateSlug(String slug, Long selfId) {
        if (slug == null || slug.isBlank()) {
            return;
        }
        if (categoryRepository.existsBySlugAndIdNot(slug, selfId)) {
            throw new BusinessException(409, "slug 已被占用：" + slug);
        }
    }

    private void apply(Category category, CategoryRequest request) {
        category.setName(request.name().trim());
        category.setSlug(request.slug() == null || request.slug().isBlank()
                ? null : request.slug().trim());
        category.setIcon(request.icon());
        category.setImage(request.image());
        category.setParentId(request.parentId());
        category.setSort(request.sort() == null ? 0 : request.sort());
    }

    private static int compare(Integer sortA, Integer sortB, Long idA, Long idB) {
        int left = sortA == null ? 0 : sortA;
        int right = sortB == null ? 0 : sortB;
        return left != right ? Integer.compare(left, right) : Long.compare(idA, idB);
    }
}
