package com.kr.mall;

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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 频道页筛选回归：品牌、价格区间、规格的分组与组合语义，以及 facet 计数。
 */
class ChannelFilterTest extends ApiTestBase {

    @Autowired private BrandRepository brandRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private ProductParamRepository paramRepository;

    private Brand brandA;
    private Brand brandB;
    private Product cheap;
    private Product premium;
    private Product kitchen;

    @BeforeEach
    void setUp() {
        productSkuRepository.deleteAll();
        productRepository.deleteAll();
        paramRepository.deleteAll();
        brandRepository.deleteAll();
        categoryRepository.deleteAll();

        brandA = saveBrand("AUDIO-A", 1);
        brandB = saveBrand("AUDIO-B", 2);

        Category digital = saveCategory("数码", "digital", null, 1);
        Category earbuds = saveCategory("耳机音箱", "earbuds", digital.getId(), 1);
        Category appliance = saveCategory("家电", "appliance", null, 2);
        Category kitchenCat = saveCategory("厨房电器", "kitchen", appliance.getId(), 1);

        cheap = saveProduct("入门耳机", brandA.getId(), earbuds.getId(), "399.00", 399,
                "颜色", List.of("黑", "白"));
        premium = saveProduct("旗舰耳机", brandB.getId(), earbuds.getId(), "1299.00", 1299,
                "颜色", List.of("黑"));
        kitchen = saveProduct("空气炸锅", brandA.getId(), kitchenCat.getId(), "259.00", 259,
                "容量", List.of("4L"));

        saveParam(cheap.getId(), "单元", "40mm");
        saveParam(premium.getId(), "单元", "50mm");
        saveParam(cheap.getId(), "续航", "28h");
    }

    private Brand saveBrand(String name, int sort) {
        Brand brand = new Brand();
        brand.setName(name);
        brand.setSort(sort);
        return brandRepository.save(brand);
    }

    private Category saveCategory(String name, String slug, Long parentId, int sort) {
        Category category = new Category();
        category.setName(name);
        category.setSlug(slug);
        category.setParentId(parentId);
        category.setSort(sort);
        return categoryRepository.save(category);
    }

    /** 一个商品 + 一组规格 + 每个规格值一个 SKU，价格库存相同 */
    private Product saveProduct(String name, Long brandId, Long categoryId,
                                String price, int stock, String groupName, List<String> values) {
        BigDecimal amount = new BigDecimal(price);
        Product product = new Product();
        product.setName(name);
        product.setBrandId(brandId);
        product.setCategoryId(categoryId);
        product.setActive(true);
        product.setMinPrice(amount);
        product.setMaxPrice(amount);
        product.setTotalStock(stock * values.size());
        product = productRepository.save(product);

        ProductSpecGroup group = new ProductSpecGroup();
        group.setProductId(product.getId());
        group.setName(groupName);
        group.setSort(0);
        group = productSpecGroupRepository.save(group);

        for (int i = 0; i < values.size(); i++) {
            ProductSpecValue value = new ProductSpecValue();
            value.setGroupId(group.getId());
            value.setProductId(product.getId());
            value.setValue(values.get(i));
            value.setSort(i);
            value = productSpecValueRepository.save(value);

            ProductSku sku = new ProductSku();
            sku.setProductId(product.getId());
            sku.setSpecKey(String.valueOf(value.getId()));
            sku.setSpecText(value.getValue());
            sku.setPrice(amount);
            sku.setStock(stock);
            sku.setActive(true);
            sku.setSpecValueIds(new LinkedHashSet<>(List.of(value.getId())));
            productSkuRepository.save(sku);
        }
        return product;
    }

    private void saveParam(Long productId, String name, String value) {
        ProductParam param = new ProductParam();
        param.setProductId(productId);
        param.setName(name);
        param.setValue(value);
        paramRepository.save(param);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> content(String path) {
        Map<String, Object> response = get(path, null);
        assertThat(code(response)).isEqualTo(200);
        return (List<Map<String, Object>>) data(response).get("content");
    }

    @Test
    @DisplayName("按品牌筛选只返回该品牌的商品")
    void filterByBrand() {
        assertThat(content("/api/products?brand=" + brandA.getId()))
                .extracting(item -> item.get("name"))
                .containsExactlyInAnyOrder("入门耳机", "空气炸锅");
        assertThat(content("/api/products?brand=" + brandA.getId() + "," + brandB.getId()))
                .hasSize(3);
    }

    @Test
    @DisplayName("价格区间按商品价格区间相交判断")
    void filterByPrice() {
        assertThat(content("/api/products?price=200-500"))
                .extracting(item -> item.get("name"))
                .containsExactlyInAnyOrder("入门耳机", "空气炸锅");
        assertThat(content("/api/products?price=400-")).hasSize(1);
    }

    @Test
    @DisplayName("规格筛选：同组多值取并集，不同组取交集")
    void filterBySpec() {
        assertThat(content("/api/products?spec=颜色:黑"))
                .extracting(item -> item.get("name"))
                .containsExactlyInAnyOrder("入门耳机", "旗舰耳机");

        assertThat(content("/api/products?spec=颜色:白"))
                .extracting(item -> item.get("name"))
                .containsExactly("入门耳机");

        assertThat(content("/api/products?spec=颜色:黑&spec=容量:4L")).isEmpty();
    }

    @Test
    @DisplayName("一级频道 slug 会覆盖其下全部二级分类")
    void channelSlugCoversChildren() {
        assertThat(content("/api/products?category=digital"))
                .extracting(item -> item.get("name"))
                .containsExactlyInAnyOrder("入门耳机", "旗舰耳机");
        assertThat(content("/api/products?category=appliance"))
                .extracting(item -> item.get("name"))
                .containsExactly("空气炸锅");
    }

    @Test
    @DisplayName("价格升序排序")
    void sortByPriceAsc() {
        assertThat(content("/api/products?sort=price_asc"))
                .extracting(item -> item.get("name"))
                .containsExactly("空气炸锅", "入门耳机", "旗舰耳机");
    }

    @Test
    @DisplayName("筛选面板给出品牌与规格值计数")
    @SuppressWarnings("unchecked")
    void facets() {
        Map<String, Object> response = get("/api/products/facets?category=earbuds", null);
        assertThat(code(response)).isEqualTo(200);
        Map<String, Object> facets = data(response);

        List<Map<String, Object>> brands = (List<Map<String, Object>>) facets.get("brands");
        assertThat(brands).hasSize(2);
        assertThat(brands).extracting(b -> b.get("name"))
                .containsExactlyInAnyOrder("AUDIO-A", "AUDIO-B");

        List<Map<String, Object>> specs = (List<Map<String, Object>>) facets.get("specs");
        assertThat(specs).hasSize(1);
        assertThat(specs.get(0).get("name")).isEqualTo("颜色");
        List<Map<String, Object>> colors = (List<Map<String, Object>>) specs.get(0).get("values");
        assertThat(colors).extracting(c -> c.get("name"))
                .containsExactlyInAnyOrder("黑", "白");
    }
}
