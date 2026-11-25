package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.common.PageResult;
import com.kr.mall.common.Paging;
import com.kr.mall.dto.BrandView;
import com.kr.mall.dto.CompareView;
import com.kr.mall.dto.FacetView;
import com.kr.mall.dto.ParamView;
import com.kr.mall.dto.ProductDetailView;
import com.kr.mall.dto.ProductSearchQuery;
import com.kr.mall.dto.ProductView;
import com.kr.mall.dto.SkuView;
import com.kr.mall.dto.SpecGroupView;
import com.kr.mall.entity.Brand;
import com.kr.mall.entity.Category;
import com.kr.mall.entity.Product;
import com.kr.mall.entity.ProductParam;
import com.kr.mall.entity.ProductSku;
import com.kr.mall.entity.ProductSpecGroup;
import com.kr.mall.entity.ProductSpecValue;
import com.kr.mall.entity.Shop;
import com.kr.mall.repository.BrandRepository;
import com.kr.mall.repository.CatalogQueryRepository;
import com.kr.mall.repository.CategoryRepository;
import com.kr.mall.repository.ProductParamRepository;
import com.kr.mall.repository.ProductRepository;
import com.kr.mall.repository.ProductSkuRepository;
import com.kr.mall.repository.ProductSpecGroupRepository;
import com.kr.mall.repository.ProductSpecValueRepository;
import com.kr.mall.repository.ReviewRepository;
import com.kr.mall.repository.ShopRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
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
 * 商品查询服务：买家端列表与详情、筛选面板、参数对比、商家与平台后台的列表。
 * <p>
 * 所有批量场景都先批量取关联数据再内存装配：店铺、品牌、规格组、规格值、SKU 各一次查询，不做逐条查询。
 */
@Service
public class ProductQueryService {

    private static final String PLATFORM_SHOP_NAME = "平台自营";
    /** 对比最多几个商品 */
    private static final int COMPARE_LIMIT = 4;
    /** facet 统计的候选集上限 */
    private static final int FACET_SAMPLE_LIMIT = 2000;

    private final ProductRepository productRepository;
    private final ProductSkuRepository skuRepository;
    private final ProductSpecGroupRepository specGroupRepository;
    private final ProductSpecValueRepository specValueRepository;
    private final ProductParamRepository paramRepository;
    private final BrandRepository brandRepository;
    private final ShopRepository shopRepository;
    private final ReviewRepository reviewRepository;
    private final CategoryRepository categoryRepository;
    private final CatalogQueryRepository catalogQueryRepository;

    public ProductQueryService(ProductRepository productRepository,
                               ProductSkuRepository skuRepository,
                               ProductSpecGroupRepository specGroupRepository,
                               ProductSpecValueRepository specValueRepository,
                               ProductParamRepository paramRepository,
                               BrandRepository brandRepository,
                               ShopRepository shopRepository,
                               ReviewRepository reviewRepository,
                               CategoryRepository categoryRepository,
                               CatalogQueryRepository catalogQueryRepository) {
        this.productRepository = productRepository;
        this.skuRepository = skuRepository;
        this.specGroupRepository = specGroupRepository;
        this.specValueRepository = specValueRepository;
        this.paramRepository = paramRepository;
        this.brandRepository = brandRepository;
        this.shopRepository = shopRepository;
        this.reviewRepository = reviewRepository;
        this.categoryRepository = categoryRepository;
        this.catalogQueryRepository = catalogQueryRepository;
    }

    // ---------------- 买家端 ----------------

    /**
     * 商品分页列表（仅上架商品）。
     * <p>
     * 筛选条件走 Specification 动态拼装；规格筛选先在 SKU 关联表里算出命中的商品集合，
     * 再作为 IN 条件并进去——不同规格组之间是「且」，同组多值是「或」。
     */
    @Transactional(readOnly = true)
    public PageResult<ProductView> search(ProductSearchQuery query) {
        Pageable pageable = Paging.of(query.page(), query.size(), sortOf(query.sort()));

        List<Long> categoryIds = resolveCategoryIds(query);
        if (categoryIds != null && categoryIds.isEmpty()) {
            return emptyPage(pageable);
        }
        SpecResolution spec = resolveSpecs(query.specs());
        if (spec.matchedNothing()) {
            return emptyPage(pageable);
        }

        Page<Product> products = productRepository.findAll(specOf(query, categoryIds, spec), pageable);
        return PageResult.of(products, mapperFor(products.getContent()));
    }

    /** 筛选面板：当前结果集里可选的品牌、规格值与价格区间 */
    @Transactional(readOnly = true)
    public FacetView facets(ProductSearchQuery query) {
        List<Long> categoryIds = resolveCategoryIds(query);
        SpecResolution spec = resolveSpecs(query.specs());
        if ((categoryIds != null && categoryIds.isEmpty()) || spec.matchedNothing()) {
            return new FacetView(List.of(), List.of(), null, null, 0);
        }

        List<Product> candidates = productRepository
                .findAll(specOf(query, categoryIds, spec),
                        PageRequest.of(0, FACET_SAMPLE_LIMIT, sortOf(query.sort())))
                .getContent();
        if (candidates.isEmpty()) {
            return new FacetView(List.of(), List.of(), null, null, 0);
        }
        List<Long> productIds = candidates.stream().map(Product::getId).toList();

        return new FacetView(brandFacets(candidates), specFacets(productIds),
                candidates.stream().map(Product::getMinPrice).filter(Objects::nonNull)
                        .min(BigDecimal::compareTo).orElse(null),
                candidates.stream().map(Product::getMaxPrice).filter(Objects::nonNull)
                        .max(BigDecimal::compareTo).orElse(null),
                candidates.size());
    }

    /** 参数对比：最多 4 个商品，参数名取并集，缺失的格子给 null */
    @Transactional(readOnly = true)
    public CompareView compare(List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            throw new BusinessException(400, "至少选择一个商品");
        }
        List<Long> ids = productIds.stream().distinct().toList();
        if (ids.size() > COMPARE_LIMIT) {
            throw new BusinessException(400, "最多对比 " + COMPARE_LIMIT + " 个商品");
        }
        Map<Long, Product> productMap = productRepository.findAllById(ids).stream()
                .filter(p -> Boolean.TRUE.equals(p.getActive()))
                .collect(Collectors.toMap(Product::getId, Function.identity(), (a, b) -> a,
                        LinkedHashMap::new));
        if (productMap.isEmpty()) {
            throw new BusinessException(404, "商品不存在或已下架");
        }

        Map<Long, String> brandNames = brandRepository.findAllById(productMap.values().stream()
                        .map(Product::getBrandId).filter(Objects::nonNull).distinct().toList())
                .stream().collect(Collectors.toMap(Brand::getId, Brand::getName));

        List<CompareView.Column> columns = ids.stream()
                .map(productMap::get).filter(Objects::nonNull)
                .map(p -> new CompareView.Column(p.getId(), p.getName(), p.getImageUrl(),
                        p.getMinPrice(), p.getMaxPrice(),
                        p.getBrandId() == null ? null : brandNames.get(p.getBrandId())))
                .toList();

        Map<Long, Map<String, String>> paramsByProduct = new HashMap<>();
        Map<String, Integer> sortOfName = new LinkedHashMap<>();
        for (ProductParam param : paramRepository
                .findByProductIdInAndComparableTrueOrderBySortAscIdAsc(productMap.keySet())) {
            paramsByProduct.computeIfAbsent(param.getProductId(), key -> new HashMap<>())
                    .put(param.getName(), param.getValue());
            sortOfName.putIfAbsent(param.getName(), param.getSort() == null ? 0 : param.getSort());
        }

        List<String> names = new ArrayList<>(sortOfName.keySet());
        names.sort(Comparator.comparingInt((String name) -> sortOfName.getOrDefault(name, 0))
                .thenComparing(Function.identity()));

        List<CompareView.Row> rows = names.stream()
                .map(name -> new CompareView.Row(name, columns.stream()
                        .map(column -> paramsByProduct
                                .getOrDefault(column.productId(), Map.of()).get(name))
                        .toList()))
                .toList();
        return new CompareView(columns, rows);
    }

    /** 商品详情：下架商品对普通用户不可见；一次返回规格矩阵、SKU、参数与评价摘要 */
    @Transactional(readOnly = true)
    public ProductDetailView detail(Long id) {
        Product product = productRepository.findById(id)
                .filter(p -> Boolean.TRUE.equals(p.getActive()))
                .orElseThrow(() -> new BusinessException(404, "商品不存在或已下架"));
        return buildDetail(product);
    }

    /** 后台详情：下架商品也要能打开编辑 */
    @Transactional(readOnly = true)
    public ProductDetailView detailForAdmin(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new BusinessException(404, "商品不存在"));
        return buildDetail(product);
    }

    private ProductDetailView buildDetail(Product product) {
        Long id = product.getId();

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

    // ---------------- 内部：筛选 ----------------

    /**
     * 分类过滤：slug 命中一级分类时把二级分类一起纳入；
     * 返回 null 表示不按分类过滤，返回空列表表示没有任何商品可能命中。
     */
    private List<Long> resolveCategoryIds(ProductSearchQuery query) {
        if (query.categoryId() != null) {
            return List.of(query.categoryId());
        }
        if (query.categorySlug() == null || query.categorySlug().isBlank()) {
            return null;
        }
        Category root = categoryRepository.findBySlug(query.categorySlug()).orElse(null);
        if (root == null) {
            return List.of();
        }
        if (root.getParentId() != null) {
            return List.of(root.getId());
        }
        List<Long> ids = new ArrayList<>();
        ids.add(root.getId());
        ids.addAll(categoryRepository.findByParentIdOrderBySortAscIdAsc(root.getId()).stream()
                .map(Category::getId).toList());
        return ids;
    }

    /** 规格筛选解析结果：命中商品集合 + 是否必然为空 */
    private record SpecResolution(List<Long> productIds, boolean matchedNothing) {
    }

    private SpecResolution resolveSpecs(List<String> specs) {
        if (specs == null || specs.isEmpty()) {
            return new SpecResolution(null, false);
        }
        Map<String, Set<String>> byGroup = new LinkedHashMap<>();
        for (String raw : specs) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            int colon = raw.indexOf(':');
            if (colon <= 0 || colon == raw.length() - 1) {
                // 格式不合法直接忽略，不因为一个脏参数把整页打成空白
                continue;
            }
            String groupName = raw.substring(0, colon).trim();
            String value = raw.substring(colon + 1).trim();
            if (!groupName.isEmpty() && !value.isEmpty()) {
                byGroup.computeIfAbsent(groupName, key -> new java.util.LinkedHashSet<>()).add(value);
            }
        }
        if (byGroup.isEmpty()) {
            return new SpecResolution(null, false);
        }

        List<Long> valueIds = new ArrayList<>();
        for (Map.Entry<String, Set<String>> entry : byGroup.entrySet()) {
            List<Long> ids = catalogQueryRepository.findSpecValueIds(entry.getKey(), entry.getValue());
            if (ids.isEmpty()) {
                return new SpecResolution(List.of(), true);
            }
            valueIds.addAll(ids);
        }
        List<Long> productIds = catalogQueryRepository
                .findProductIdsMatchingSpecs(valueIds, byGroup.size());
        return new SpecResolution(productIds, productIds.isEmpty());
    }

    private Specification<Product> specOf(ProductSearchQuery query, List<Long> categoryIds,
                                          SpecResolution spec) {
        String keyword = query.keyword() == null || query.keyword().isBlank()
                ? null : query.keyword().trim().toLowerCase();
        return (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isTrue(root.get("active")));
            if (categoryIds != null) {
                predicates.add(root.get("categoryId").in(categoryIds));
            }
            if (query.brandIds() != null && !query.brandIds().isEmpty()) {
                predicates.add(root.get("brandId").in(query.brandIds()));
            }
            // 价格区间按「商品价格区间与筛选区间相交」判断，而不是只看最低价
            if (query.minPrice() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("maxPrice"), query.minPrice()));
            }
            if (query.maxPrice() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("minPrice"), query.maxPrice()));
            }
            if (keyword != null) {
                predicates.add(cb.like(cb.lower(root.get("name")), "%" + keyword + "%"));
            }
            if (spec.productIds() != null) {
                predicates.add(root.get("id").in(spec.productIds()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private Sort sortOf(String sort) {
        String key = sort == null ? "" : sort;
        return switch (key) {
            case "price_asc" -> Sort.by(Sort.Direction.ASC, "minPrice").and(Sort.by(Sort.Direction.ASC, "id"));
            case "price_desc" -> Sort.by(Sort.Direction.DESC, "minPrice").and(Sort.by(Sort.Direction.ASC, "id"));
            case "sales_desc" -> Sort.by(Sort.Direction.DESC, "sales").and(Sort.by(Sort.Direction.DESC, "id"));
            case "new" -> Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"));
            default -> Sort.by(Sort.Direction.DESC, "id");
        };
    }

    private PageResult<ProductView> emptyPage(Pageable pageable) {
        return PageResult.of(new PageImpl<>(List.of(), pageable, 0), List.of());
    }

    private List<FacetView.FacetItem> brandFacets(List<Product> candidates) {
        Map<Long, Long> counts = new LinkedHashMap<>();
        for (Product product : candidates) {
            if (product.getBrandId() != null) {
                counts.merge(product.getBrandId(), 1L, Long::sum);
            }
        }
        Map<Long, Brand> brands = brandRepository.findAllById(counts.keySet()).stream()
                .collect(Collectors.toMap(Brand::getId, Function.identity()));
        return counts.entrySet().stream()
                .filter(entry -> brands.containsKey(entry.getKey()))
                .map(entry -> new FacetView.FacetItem(entry.getKey(),
                        brands.get(entry.getKey()).getName(), entry.getValue()))
                .sorted(Comparator.comparingLong(FacetView.FacetItem::count).reversed()
                        .thenComparing(FacetView.FacetItem::name))
                .toList();
    }

    /** 规格 facet：同名规格组跨商品合并，用户看到的是「颜色」这一组 */
    private List<FacetView.FacetGroup> specFacets(List<Long> productIds) {
        Map<Long, Set<Long>> productsByValue = new HashMap<>();
        for (Object[] row : catalogQueryRepository.findSpecValueCoverage(productIds)) {
            long productId = ((Number) row[0]).longValue();
            long valueId = ((Number) row[1]).longValue();
            productsByValue.computeIfAbsent(valueId, key -> new HashSet<>()).add(productId);
        }
        if (productsByValue.isEmpty()) {
            return List.of();
        }
        Map<Long, ProductSpecValue> values = specValueRepository.findAllById(productsByValue.keySet())
                .stream().collect(Collectors.toMap(ProductSpecValue::getId, Function.identity()));
        Map<Long, ProductSpecGroup> groups = specGroupRepository
                .findAllById(values.values().stream().map(ProductSpecValue::getGroupId).distinct().toList())
                .stream().collect(Collectors.toMap(ProductSpecGroup::getId, Function.identity()));

        // 同名规格组跨商品合并；同名的规格值也合并，计数是「有多少个商品提供这个值」
        Map<String, Long> groupIdByName = new LinkedHashMap<>();
        Map<String, Integer> sortByName = new LinkedHashMap<>();
        Map<String, Map<String, Set<Long>>> productsByValueName = new LinkedHashMap<>();
        for (ProductSpecValue value : values.values()) {
            ProductSpecGroup group = groups.get(value.getGroupId());
            if (group == null) {
                continue;
            }
            Set<Long> products = productsByValue.getOrDefault(value.getId(), Set.of());
            if (products.isEmpty()) {
                continue;
            }
            groupIdByName.putIfAbsent(group.getName(), group.getId());
            sortByName.putIfAbsent(group.getName(), group.getSort() == null ? 0 : group.getSort());
            productsByValueName
                    .computeIfAbsent(group.getName(), key -> new LinkedHashMap<>())
                    .computeIfAbsent(value.getValue(), key -> new HashSet<>())
                    .addAll(products);
        }

        List<FacetView.FacetGroup> facets = new ArrayList<>(groupIdByName.size());
        groupIdByName.keySet().stream()
                .sorted(Comparator.comparingInt((String name) -> sortByName.getOrDefault(name, 0))
                        .thenComparing(Function.identity()))
                .forEach(groupName -> {
                    // 规格值用「组名:值」文案筛选，跨商品没有统一 ID，因此 id 给 null
                    List<FacetView.FacetItem> items = productsByValueName.get(groupName)
                            .entrySet().stream()
                            .map(entry -> new FacetView.FacetItem(null, entry.getKey(),
                                    entry.getValue().size()))
                            .sorted(Comparator.comparingLong(FacetView.FacetItem::count).reversed()
                                    .thenComparing(FacetView.FacetItem::name))
                            .toList();
                    facets.add(new FacetView.FacetGroup(groupIdByName.get(groupName), groupName, items));
                });
        return facets;
    }

    // ---------------- 内部：装配 ----------------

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
