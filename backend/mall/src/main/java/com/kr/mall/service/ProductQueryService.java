package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.common.PageResult;
import com.kr.mall.common.Paging;
import com.kr.mall.dto.BrandView;
import com.kr.mall.dto.ParamView;
import com.kr.mall.dto.ProductDetailView;
import com.kr.mall.dto.ProductView;
import com.kr.mall.dto.SkuView;
import com.kr.mall.dto.SpecGroupView;
import com.kr.mall.entity.Brand;
import com.kr.mall.entity.Product;
import com.kr.mall.entity.ProductSku;
import com.kr.mall.entity.ProductSpecGroup;
import com.kr.mall.entity.ProductSpecValue;
import com.kr.mall.entity.Shop;
import com.kr.mall.repository.BrandRepository;
import com.kr.mall.repository.ProductParamRepository;
import com.kr.mall.repository.ProductRepository;
import com.kr.mall.repository.ProductSkuRepository;
import com.kr.mall.repository.ProductSpecGroupRepository;
import com.kr.mall.repository.ProductSpecValueRepository;
import com.kr.mall.repository.ReviewRepository;
import com.kr.mall.repository.ShopRepository;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 商品查询服务：买家端列表与详情、商家与平台后台的列表。
 * <p>
 * 所有批量场景都先批量取关联数据再内存装配：店铺、品牌、规格组、规格值、SKU 各一次查询，不做逐条查询。
 */
@Service
public class ProductQueryService {

    private static final String PLATFORM_SHOP_NAME = "平台自营";

    private final ProductRepository productRepository;
    private final ProductSkuRepository skuRepository;
    private final ProductSpecGroupRepository specGroupRepository;
    private final ProductSpecValueRepository specValueRepository;
    private final ProductParamRepository paramRepository;
    private final BrandRepository brandRepository;
    private final ShopRepository shopRepository;
    private final ReviewRepository reviewRepository;

    public ProductQueryService(ProductRepository productRepository,
                               ProductSkuRepository skuRepository,
                               ProductSpecGroupRepository specGroupRepository,
                               ProductSpecValueRepository specValueRepository,
                               ProductParamRepository paramRepository,
                               BrandRepository brandRepository,
                               ShopRepository shopRepository,
                               ReviewRepository reviewRepository) {
        this.productRepository = productRepository;
        this.skuRepository = skuRepository;
        this.specGroupRepository = specGroupRepository;
        this.specValueRepository = specValueRepository;
        this.paramRepository = paramRepository;
        this.brandRepository = brandRepository;
        this.shopRepository = shopRepository;
        this.reviewRepository = reviewRepository;
    }

    // ---------------- 买家端 ----------------

    /** 商品分页列表（仅上架商品） */
    @Transactional(readOnly = true)
    public PageResult<ProductView> search(Long categoryId, String keyword, int page, int size) {
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        Page<Product> products = productRepository.searchActive(
                categoryId, normalizedKeyword, Paging.of(page, size, Paging.ID_DESC));
        return PageResult.of(products, mapperFor(products.getContent()));
    }

    /** 商品详情：下架商品对普通用户不可见；一次返回规格矩阵、SKU、参数与评价摘要 */
    @Transactional(readOnly = true)
    public ProductDetailView detail(Long id) {
        Product product = productRepository.findById(id)
                .filter(p -> Boolean.TRUE.equals(p.getActive()))
                .orElseThrow(() -> new BusinessException(404, "商品不存在或已下架"));

        List<ProductSku> activeSkus = skuRepository.findByProductIdOrderByIdAsc(id).stream()
                .filter(sku -> Boolean.TRUE.equals(sku.getActive()))
                .toList();

        // 规格结构由可售 SKU 反推：没有被任何可售 SKU 使用的规格值不会出现在买家端
        List<ProductSpecValue> usedValues = loadValuesUsedBy(activeSkus);
        List<ProductSpecGroup> groups = loadGroupsOf(usedValues);
        Map<Long, Integer> groupIndex = new HashMap<>();
        for (int i = 0; i < groups.size(); i++) {
            groupIndex.put(groups.get(i).getId(), i);
        }
        Map<Long, List<ProductSpecValue>> valuesByGroup = usedValues.stream()
                .filter(v -> groupIndex.containsKey(v.getGroupId()))
                .collect(Collectors.groupingBy(ProductSpecValue::getGroupId,
                        LinkedHashMap::new, Collectors.toList()));

        List<SpecGroupView> specs = groups.stream()
                .map(group -> new SpecGroupView(group.getId(), group.getName(),
                        valuesByGroup.getOrDefault(group.getId(), List.of()).stream()
                                .map(v -> new SpecGroupView.Value(v.getId(), v.getValue()))
                                .toList()))
                .toList();

        Map<Long, Long> valueToGroup = usedValues.stream()
                .collect(Collectors.toMap(ProductSpecValue::getId, ProductSpecValue::getGroupId));
        List<SkuView> skus = activeSkus.stream()
                .map(sku -> new SkuView(sku.getId(),
                        orderedValueIds(sku, valueToGroup, groupIndex),
                        sku.getSpecText(), sku.getPrice(), sku.getStock(), sku.getImageUrl(),
                        sku.getActive()))
                .toList();

        List<ParamView> params = paramRepository.findByProductIdOrderBySortAscIdAsc(id).stream()
                .map(ParamView::from)
                .toList();

        BrandView brand = product.getBrandId() == null ? null
                : brandRepository.findById(product.getBrandId()).map(BrandView::from).orElse(null);

        List<Object[]> stats = reviewRepository.statsByProductId(id);
        Object[] row = stats.isEmpty() ? new Object[]{0L, null} : stats.get(0);
        long reviewCount = ((Number) row[0]).longValue();
        Double avgRating = row[1] == null
                ? null
                : Math.round(((Number) row[1]).doubleValue() * 10) / 10.0;

        int totalStock = product.getTotalStock() == null ? 0 : product.getTotalStock();
        return new ProductDetailView(product.getId(), product.getName(), product.getSubTitle(),
                product.getDescription(), product.getImageUrl(), product.getCategoryId(),
                product.getShopId(), shopNameOf(product.getShopId()), product.getActive(),
                product.getMinPrice(), product.getMaxPrice(), totalStock, totalStock > 0,
                product.getSales(), brand, specs, skus, params, reviewCount, avgRating);
    }

    // ---------------- 后台 ----------------

    @Transactional(readOnly = true)
    public PageResult<ProductView> listForMerchant(Long shopId, int page, int size) {
        Page<Product> products = productRepository.findByShopId(shopId, Paging.of(page, size, Paging.ID_DESC));
        return PageResult.of(products, mapperFor(products.getContent()));
    }

    @Transactional(readOnly = true)
    public PageResult<ProductView> listForAdmin(int page, int size) {
        Page<Product> products = productRepository.findAll(Paging.of(page, size, Paging.ID_DESC));
        return PageResult.of(products, mapperFor(products.getContent()));
    }

    /** 单条商品转列表视图，写接口保存后回显用 */
    @Transactional(readOnly = true)
    public ProductView view(Product product) {
        return mapperFor(List.of(product)).apply(product);
    }

    // ---------------- 内部 ----------------

    /** 批量装配：一次查店铺、一次查品牌，避免逐条查询 */
    private Function<Product, ProductView> mapperFor(List<Product> products) {
        List<Long> shopIds = products.stream()
                .map(Product::getShopId).filter(Objects::nonNull).distinct().toList();
        Map<Long, String> shopNames = shopRepository.findAllById(shopIds).stream()
                .collect(Collectors.toMap(Shop::getId,
                        s -> s.getName() == null ? "未知店铺" : s.getName(),
                        (a, b) -> a));

        List<Long> brandIds = products.stream()
                .map(Product::getBrandId).filter(Objects::nonNull).distinct().toList();
        Map<Long, String> brandNames = brandRepository.findAllById(brandIds).stream()
                .collect(Collectors.toMap(Brand::getId, Brand::getName, (a, b) -> a));

        return product -> ProductView.from(product,
                product.getShopId() == null
                        ? PLATFORM_SHOP_NAME
                        : shopNames.getOrDefault(product.getShopId(), "未知店铺"),
                product.getBrandId() == null ? null : brandNames.get(product.getBrandId()));
    }

    /** 一次查询取出所有可售 SKU 用到的规格值，按 sort、id 升序 */
    private List<ProductSpecValue> loadValuesUsedBy(List<ProductSku> skus) {
        Set<Long> valueIds = new HashSet<>();
        for (ProductSku sku : skus) {
            valueIds.addAll(sku.getSpecValueIds());
        }
        if (valueIds.isEmpty()) {
            return List.of();
        }
        List<ProductSpecValue> values = new ArrayList<>(specValueRepository.findAllById(valueIds));
        values.sort(Comparator
                .comparing((ProductSpecValue v) -> v.getSort() == null ? 0 : v.getSort())
                .thenComparing(ProductSpecValue::getId));
        return values;
    }

    /** 规格组按 sort、id 升序，且只保留确有规格值的组 */
    private List<ProductSpecGroup> loadGroupsOf(List<ProductSpecValue> values) {
        Set<Long> groupIds = values.stream()
                .map(ProductSpecValue::getGroupId).collect(Collectors.toSet());
        if (groupIds.isEmpty()) {
            return List.of();
        }
        List<ProductSpecGroup> groups = new ArrayList<>(specGroupRepository.findAllById(groupIds));
        groups.sort(Comparator
                .comparing((ProductSpecGroup g) -> g.getSort() == null ? 0 : g.getSort())
                .thenComparing(ProductSpecGroup::getId));
        return groups;
    }

    /** SKU 的规格值 ID 按规格组顺序输出，前端构建矩阵时不用再排序 */
    private List<Long> orderedValueIds(ProductSku sku,
                                       Map<Long, Long> valueToGroup,
                                       Map<Long, Integer> groupIndex) {
        List<Long> ordered = new ArrayList<>(sku.getSpecValueIds());
        ordered.sort(Comparator.comparingInt(valueId -> {
            Long groupId = valueToGroup.get(valueId);
            Integer index = groupId == null ? null : groupIndex.get(groupId);
            return index == null ? Integer.MAX_VALUE : index;
        }));
        return ordered;
    }

    private String shopNameOf(Long shopId) {
        if (shopId == null) {
            return PLATFORM_SHOP_NAME;
        }
        return shopRepository.findById(shopId).map(Shop::getName).orElse("未知店铺");
    }
}
