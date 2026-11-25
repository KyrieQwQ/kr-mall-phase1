package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.common.PageResult;
import com.kr.mall.common.Paging;
import com.kr.mall.dto.ProductRequest;
import com.kr.mall.dto.ProductView;
import com.kr.mall.entity.Category;
import com.kr.mall.entity.Product;
import com.kr.mall.entity.Shop;
import com.kr.mall.repository.CategoryRepository;
import com.kr.mall.repository.ProductRepository;
import com.kr.mall.repository.ReviewRepository;
import com.kr.mall.repository.ShopRepository;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 商品服务：前台查询、商家商品管理、平台商品管理。
 * <p>
 * 主要解决三个问题：
 * <ol>
 *     <li>N+1：商品列表统一批量查询店铺名称，不再为每个商品查一次 shops；</li>
 *     <li>越权：商家的写操作先按 (id, shopId) 校验归属，再修改；</li>
 *     <li>批量赋值：只接收 ProductRequest，shopId 由服务端注入。</li>
 * </ol>
 */
@Service
public class ProductService {

    private static final String PLATFORM_SHOP_NAME = "平台自营";

    private final ProductRepository productRepository;
    private final ShopRepository shopRepository;
    private final CategoryRepository categoryRepository;
    private final ReviewRepository reviewRepository;

    public ProductService(ProductRepository productRepository,
                          ShopRepository shopRepository,
                          CategoryRepository categoryRepository,
                          ReviewRepository reviewRepository) {
        this.productRepository = productRepository;
        this.shopRepository = shopRepository;
        this.categoryRepository = categoryRepository;
        this.reviewRepository = reviewRepository;
    }

    // ---------------- 前台 ----------------

    /** 前台商品分页查询（仅上架商品） */
    @Transactional(readOnly = true)
    public PageResult<ProductView> search(Long categoryId, String keyword, int page, int size) {
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        Page<Product> products = productRepository.searchActive(
                categoryId, normalizedKeyword, Paging.of(page, size, Paging.ID_DESC));
        return pageOf(products);
    }

    /** 前台商品详情：下架商品对普通用户不可见；顺带返回评价数量与平均分 */
    @Transactional(readOnly = true)
    public ProductView detail(Long id) {
        Product product = productRepository.findById(id)
                .filter(p -> Boolean.TRUE.equals(p.getActive()))
                .orElseThrow(() -> new BusinessException(404, "商品不存在或已下架"));

        // 聚合查询总返回一行；count 不会为 null，avg 在无评价时为 null
        List<Object[]> stats = reviewRepository.statsByProductId(id);
        Object[] row = stats.isEmpty() ? new Object[]{0L, null} : stats.get(0);
        long reviewCount = ((Number) row[0]).longValue();
        Double avgRating = row[1] == null
                ? null
                : Math.round(((Number) row[1]).doubleValue() * 10) / 10.0;
        return ProductView.from(product, shopNameOf(product.getShopId()), reviewCount, avgRating);
    }

    // ---------------- 商家 ----------------

    @Transactional(readOnly = true)
    public PageResult<ProductView> listForMerchant(Long shopId, int page, int size) {
        Page<Product> products = productRepository.findByShopId(
                shopId, Paging.of(page, size, Paging.ID_DESC));
        return pageOf(products);
    }

    @Transactional
    public ProductView createForMerchant(Long shopId, ProductRequest request) {
        validateCategory(request.categoryId(), shopId);
        Product product = new Product();
        apply(product, request, true);
        product.setShopId(shopId);
        return ProductView.from(productRepository.save(product), shopNameOf(shopId));
    }

    @Transactional
    public ProductView updateForMerchant(Long shopId, Long productId, ProductRequest request) {
        Product product = requireOwnedProduct(shopId, productId);
        validateCategory(request.categoryId(), shopId);
        apply(product, request, false);
        // 正在被管理的实体，脏检查会在事务提交时写库；@Version 负责并发冲突检测
        return ProductView.from(product, shopNameOf(shopId));
    }

    @Transactional
    public void deleteForMerchant(Long shopId, Long productId) {
        Product product = requireOwnedProduct(shopId, productId);
        productRepository.delete(product);
    }

    // ---------------- 平台管理员 ----------------

    @Transactional(readOnly = true)
    public PageResult<ProductView> listForAdmin(int page, int size) {
        Page<Product> products = productRepository.findAll(Paging.of(page, size, Paging.ID_DESC));
        return pageOf(products);
    }

    @Transactional
    public ProductView createForAdmin(ProductRequest request) {
        validateCategory(request.categoryId(), null);
        Product product = new Product();
        apply(product, request, true);
        // 平台新增的商品归平台自营（shopId = null）
        product.setShopId(null);
        return ProductView.from(productRepository.save(product), PLATFORM_SHOP_NAME);
    }

    @Transactional
    public ProductView updateForAdmin(Long productId, ProductRequest request) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new BusinessException(404, "商品不存在"));
        validateCategory(request.categoryId(), null);
        apply(product, request, false);
        // 托管实体由脏检查落库，不额外 save
        return ProductView.from(product, shopNameOf(product.getShopId()));
    }

    @Transactional
    public void deleteForAdmin(Long productId) {
        if (!productRepository.existsById(productId)) {
            throw new BusinessException(404, "商品不存在");
        }
        productRepository.deleteById(productId);
    }

    // ---------------- 内部 ----------------

    /** 商家只能操作自己店铺的商品 */
    private Product requireOwnedProduct(Long shopId, Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new BusinessException(404, "商品不存在"));
        if (shopId == null || !shopId.equals(product.getShopId())) {
            // 统一返回 403，不透露商品是否存在于别的店铺
            throw new BusinessException(403, "无权操作其他店铺的商品");
        }
        return product;
    }

    /**
     * 分类归属校验：商家只能使用平台公共分类或自己的私有分类。
     *
     * @param ownerShopId 商家的 shopId；管理员传 null 表示不限制
     */
    private void validateCategory(Long categoryId, Long ownerShopId) {
        if (categoryId == null) {
            return;
        }
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new BusinessException(400, "分类不存在"));
        if (ownerShopId != null && category.getShopId() != null
                && !ownerShopId.equals(category.getShopId())) {
            throw new BusinessException(403, "不能使用其他店铺的私有分类");
        }
    }

    /** 把 DTO 的字段应用到实体上（白名单复制，未提供的字段保持原值） */
    private void apply(Product product, ProductRequest request, boolean creating) {
        product.setName(request.name().trim());
        product.setDescription(request.description());
        product.setPrice(request.price());
        product.setStock(request.stock());
        product.setImageUrl(request.imageUrl());
        product.setCategoryId(request.categoryId());
        if (request.active() != null) {
            product.setActive(request.active());
        } else if (creating) {
            product.setActive(true);
        }
    }

    /** 统一「当前页批量装配 + 分页元数据」的返回形态 */
    private PageResult<ProductView> pageOf(Page<Product> products) {
        return PageResult.of(products, toViewMapper(products.getContent()));
    }

    /** 批量查店铺名，返回「Product -> ProductView」的转换函数，避免逐条查询 */
    private Function<Product, ProductView> toViewMapper(List<Product> products) {
        List<Long> shopIds = products.stream()
                .map(Product::getShopId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, String> shopNames = shopRepository.findAllById(shopIds).stream()
                .collect(Collectors.toMap(Shop::getId,
                        s -> s.getName() == null ? "未知店铺" : s.getName()));
        return p -> ProductView.from(p,
                p.getShopId() == null ? PLATFORM_SHOP_NAME
                        : shopNames.getOrDefault(p.getShopId(), "未知店铺"));
    }

    private String shopNameOf(Long shopId) {
        if (shopId == null) {
            return PLATFORM_SHOP_NAME;
        }
        return shopRepository.findById(shopId).map(Shop::getName).orElse("未知店铺");
    }
}
