package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.dto.ParamInput;
import com.kr.mall.dto.ProductSaveRequest;
import com.kr.mall.dto.SkuInput;
import com.kr.mall.dto.SpecGroupInput;
import com.kr.mall.entity.Brand;
import com.kr.mall.entity.Category;
import com.kr.mall.entity.Product;
import com.kr.mall.entity.ProductParam;
import com.kr.mall.entity.ProductSku;
import com.kr.mall.entity.ProductSpecGroup;
import com.kr.mall.entity.ProductSpecValue;
import com.kr.mall.repository.BrandRepository;
import com.kr.mall.repository.CategoryRepository;
import com.kr.mall.repository.ProductParamRepository;
import com.kr.mall.repository.ProductRepository;
import com.kr.mall.repository.ProductSkuRepository;
import com.kr.mall.repository.ProductSpecGroupRepository;
import com.kr.mall.repository.ProductSpecValueRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 商品写服务：后台新增、修改、删除商品，并维护规格、SKU 与参数。
 * <p>
 * 关键规则：
 * <ul>
 *     <li>商品只有一个价格区间与聚合库存，真实值由可售 SKU 汇总而来，不接受前端直接写；</li>
 *     <li>SKU 以「规格值 ID 升序拼接的唯一键」识别，改名不换身份，重复提交同组合不会产生新行；</li>
 *     <li>被移除的 SKU 做软删（active=false），不物理删——历史订单退款回补库存时还要用它；</li>
 *     <li>规格组与规格值只增不删，详情页由可售 SKU 反推展示，废弃的规格值自然不会出现。</li>
 * </ul>
 */
@Service
public class ProductWriteService {


    private final ProductRepository productRepository;
    private final ProductSkuRepository skuRepository;
    private final ProductSpecGroupRepository specGroupRepository;
    private final ProductSpecValueRepository specValueRepository;
    private final ProductParamRepository paramRepository;
    private final BrandRepository brandRepository;
    private final CategoryRepository categoryRepository;

    public ProductWriteService(ProductRepository productRepository,
                               ProductSkuRepository skuRepository,
                               ProductSpecGroupRepository specGroupRepository,
                               ProductSpecValueRepository specValueRepository,
                               ProductParamRepository paramRepository,
                               BrandRepository brandRepository,
                               CategoryRepository categoryRepository) {
        this.productRepository = productRepository;
        this.skuRepository = skuRepository;
        this.specGroupRepository = specGroupRepository;
        this.specValueRepository = specValueRepository;
        this.paramRepository = paramRepository;
        this.brandRepository = brandRepository;
        this.categoryRepository = categoryRepository;
    }

    // ---------------- 商家 ----------------

    @Transactional
    public Product createForMerchant(Long shopId, ProductSaveRequest request) {
        validateCategory(request.categoryId(), shopId);
        Product product = new Product();
        product.setShopId(shopId);
        product.setActive(Boolean.TRUE.equals(request.active()));
        applyBasicFields(product, request, true);
        Product saved = productRepository.save(product);
        syncCatalog(saved, request);
        return saved;
    }

    @Transactional
    public Product updateForMerchant(Long shopId, Long productId, ProductSaveRequest request) {
        Product product = requireOwnedProduct(shopId, productId);
        validateCategory(request.categoryId(), shopId);
        applyBasicFields(product, request, false);
        syncCatalog(product, request);
        return product;
    }

    @Transactional
    public void deleteForMerchant(Long shopId, Long productId) {
        deleteProduct(requireOwnedProduct(shopId, productId));
    }

    // ---------------- 平台管理员 ----------------

    @Transactional
    public Product createForAdmin(ProductSaveRequest request) {
        validateCategory(request.categoryId(), null);
        Product product = new Product();
        // 管理员创建的商品归平台自营（shopId = null）
        product.setShopId(null);
        product.setActive(Boolean.TRUE.equals(request.active()));
        applyBasicFields(product, request, true);
        Product saved = productRepository.save(product);
        syncCatalog(saved, request);
        return saved;
    }

    @Transactional
    public Product updateForAdmin(Long productId, ProductSaveRequest request) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new BusinessException(404, "商品不存在"));
        validateCategory(request.categoryId(), null);
        applyBasicFields(product, request, false);
        syncCatalog(product, request);
        return product;
    }

    @Transactional
    public void deleteForAdmin(Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new BusinessException(404, "商品不存在"));
        deleteProduct(product);
    }

    // ---------------- 内部：字段与校验 ----------------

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

    private void applyBasicFields(Product product, ProductSaveRequest request, boolean creating) {
        product.setName(request.name().trim());
        product.setSubTitle(trimToNull(request.subTitle()));
        product.setDescription(request.description());
        product.setImageUrl(request.imageUrl());
        product.setCategoryId(request.categoryId());
        product.setBrandId(resolveBrandId(request.brandId()));
        if (request.active() != null) {
            product.setActive(request.active());
        } else if (creating) {
            product.setActive(true);
        }
    }

    /** 品牌必须存在且未停用；为空表示不挂品牌 */
    private Long resolveBrandId(Long brandId) {
        if (brandId == null) {
            return null;
        }
        Brand brand = brandRepository.findById(brandId)
                .orElseThrow(() -> new BusinessException(400, "品牌不存在"));
        if (!Brand.STATUS_ACTIVE.equals(brand.getStatus())) {
            throw new BusinessException(400, "品牌已停用：" + brand.getName());
        }
        return brandId;
    }

    // ---------------- 内部：规格与 SKU 同步 ----------------

    private void syncCatalog(Product product, ProductSaveRequest request) {
        Long productId = product.getId();
        List<SpecGroupInput> specs = request.specs();
        List<SkuInput> skuInputs = request.skus();

        Map<String, ProductSpecGroup> groups = syncSpecGroups(productId, specs);
        Map<String, ProductSpecValue> values = syncSpecValues(productId, specs, groups);

        List<ProductSku> existing = skuRepository.findByProductIdOrderByIdAsc(productId);
        Map<String, ProductSku> existingByKey = existing.stream()
                .collect(Collectors.toMap(ProductSku::getSpecKey, Function.identity(),
                        (a, b) -> a, LinkedHashMap::new));

        List<ProductSku> activeSkus = new ArrayList<>();
        Map<String, Boolean> seenKeys = new HashMap<>();

        for (SkuInput input : skuInputs) {
            if (input.specValues().size() != specs.size()) {
                throw new BusinessException(400,
                        "每个 SKU 必须为全部规格各选一个值，期望 " + specs.size()
                                + " 个，实际 " + input.specValues().size() + " 个");
            }
            List<Long> valueIds = new ArrayList<>(specs.size());
            List<String> texts = new ArrayList<>(specs.size());
            for (int i = 0; i < specs.size(); i++) {
                String groupName = specs.get(i).name().trim();
                String valueText = input.specValues().get(i) == null
                        ? "" : input.specValues().get(i).trim();
                ProductSpecValue specValue = values.get(keyOf(groups.get(groupName).getId(), valueText));
                if (specValue == null) {
                    throw new BusinessException(400,
                            "SKU 中出现了未声明的规格值：" + groupName + " = " + valueText);
                }
                valueIds.add(specValue.getId());
                texts.add(specValue.getValue());
            }

            String specKey = specKeyOf(valueIds);
            if (seenKeys.put(specKey, Boolean.TRUE) != null) {
                throw new BusinessException(400, "存在重复的规格组合：" + String.join(" / ", texts));
            }

            ProductSku sku = existingByKey.get(specKey);
            if (sku == null) {
                sku = new ProductSku();
                sku.setProductId(productId);
                sku.setSpecKey(specKey);
            }
            sku.setSpecValueIds(new LinkedHashSet<>(valueIds));
            sku.setSpecText(String.join(" / ", texts));
            sku.setPrice(input.price());
            sku.setStock(input.stock());
            sku.setImageUrl(trimToNull(input.imageUrl()));
            sku.setActive(input.active() == null || input.active());
            ProductSku saved = skuRepository.save(sku);
            if (Boolean.TRUE.equals(saved.getActive())) {
                activeSkus.add(saved);
            }
        }

        // 请求里没有的组合做软删：历史订单退款回补库存时还要用到它
        for (ProductSku old : existing) {
            if (!seenKeys.containsKey(old.getSpecKey()) && Boolean.TRUE.equals(old.getActive())) {
                old.setActive(false);
                skuRepository.save(old);
            }
        }

        syncParams(productId, request.params());
        refreshAggregates(product, activeSkus);
    }

    /** 规格组按名称找或建，排序按请求里的顺序 */
    private Map<String, ProductSpecGroup> syncSpecGroups(Long productId, List<SpecGroupInput> specs) {
        Map<String, ProductSpecGroup> existingByName = specGroupRepository
                .findByProductIdOrderBySortAscIdAsc(productId).stream()
                .collect(Collectors.toMap(ProductSpecGroup::getName, Function.identity(),
                        (a, b) -> a, LinkedHashMap::new));
        Map<String, ProductSpecGroup> resolved = new LinkedHashMap<>();
        for (int i = 0; i < specs.size(); i++) {
            String name = specs.get(i).name().trim();
            if (resolved.containsKey(name)) {
                throw new BusinessException(400, "规格名重复：" + name);
            }
            ProductSpecGroup group = existingByName.get(name);
            if (group == null) {
                group = new ProductSpecGroup();
                group.setProductId(productId);
                group.setName(name);
                group.setSort(i);
                group = specGroupRepository.save(group);
            } else if (!Integer.valueOf(i).equals(group.getSort())) {
                group.setSort(i);
                group = specGroupRepository.save(group);
            }
            resolved.put(name, group);
        }
        return resolved;
    }

    /** 规格值按「组 + 值文本」找或建 */
    private Map<String, ProductSpecValue> syncSpecValues(Long productId,
                                                         List<SpecGroupInput> specs,
                                                         Map<String, ProductSpecGroup> groups) {
        Map<String, ProductSpecValue> existing = specValueRepository
                .findByProductIdOrderByGroupIdAscSortAscIdAsc(productId).stream()
                .collect(Collectors.toMap(v -> keyOf(v.getGroupId(), v.getValue()),
                        Function.identity(), (a, b) -> a, LinkedHashMap::new));

        Map<String, ProductSpecValue> resolved = new LinkedHashMap<>();
        for (SpecGroupInput spec : specs) {
            ProductSpecGroup group = groups.get(spec.name().trim());
            List<String> values = spec.values().stream().map(String::trim).toList();
            for (int i = 0; i < values.size(); i++) {
                String key = keyOf(group.getId(), values.get(i));
                if (resolved.containsKey(key)) {
                    continue;
                }
                ProductSpecValue value = existing.get(key);
                if (value == null) {
                    value = new ProductSpecValue();
                    value.setGroupId(group.getId());
                    value.setProductId(productId);
                    value.setValue(values.get(i));
                    value.setSort(i);
                    value = specValueRepository.save(value);
                } else if (!Integer.valueOf(i).equals(value.getSort())) {
                    value.setSort(i);
                    value = specValueRepository.save(value);
                }
                resolved.put(key, value);
            }
        }
        return resolved;
    }

    /** 参数整体替换：参数是纯展示数据，没有历史引用需要保留 */
    private void syncParams(Long productId, List<ParamInput> params) {
        paramRepository.deleteByProductId(productId);
        if (params == null || params.isEmpty()) {
            return;
        }
        List<ProductParam> rows = new ArrayList<>(params.size());
        for (int i = 0; i < params.size(); i++) {
            ParamInput input = params.get(i);
            ProductParam row = new ProductParam();
            row.setProductId(productId);
            row.setName(input.name().trim());
            row.setValue(input.value().trim());
            row.setSort(i);
            row.setComparable(input.comparable() == null || input.comparable());
            rows.add(row);
        }
        paramRepository.saveAll(rows);
    }

    /**
     * 用可售 SKU 重算商品的聚合价格与库存。
     * <p>
     * price / stock 是旧读取路径的镜像字段，V3 迁移删除；min/max/total 是买家端真正使用的聚合值。
     */
    private void refreshAggregates(Product product, List<ProductSku> activeSkus) {
        BigDecimal min = null;
        BigDecimal max = null;
        int totalStock = 0;
        for (ProductSku sku : activeSkus) {
            if (sku.getPrice() != null) {
                min = min == null || sku.getPrice().compareTo(min) < 0 ? sku.getPrice() : min;
                max = max == null || sku.getPrice().compareTo(max) > 0 ? sku.getPrice() : max;
            }
            if (sku.getStock() != null) {
                totalStock += sku.getStock();
            }
        }
        BigDecimal low = min == null ? BigDecimal.ZERO : min;
        BigDecimal high = max == null ? BigDecimal.ZERO : max;
        product.setMinPrice(low);
        product.setMaxPrice(high);
        product.setTotalStock(totalStock);
        product.setPrice(low);
        product.setStock(totalStock);
        productRepository.save(product);
    }

    /** 删除商品连同它的规格、SKU 与参数 */
    private void deleteProduct(Product product) {
        Long productId = product.getId();
        skuRepository.deleteAll(skuRepository.findByProductIdOrderByIdAsc(productId));
        specValueRepository.deleteByProductId(productId);
        specGroupRepository.deleteByProductId(productId);
        paramRepository.deleteByProductId(productId);
        productRepository.delete(product);
    }

    // ---------------- 内部：工具 ----------------

    /** 规格值 ID 升序拼接，唯一标识一个组合；排序保证同一组合只有一种写法 */
    private String specKeyOf(List<Long> valueIds) {
        return valueIds.stream().sorted(Comparator.naturalOrder())
                .map(String::valueOf)
                .collect(Collectors.joining("-"));
    }

    private String keyOf(Long groupId, String value) {
        return groupId + "\u0000" + value;
    }

    private String trimToNull(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
