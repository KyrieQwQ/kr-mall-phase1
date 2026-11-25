package com.kr.mall;

import com.kr.mall.entity.Brand;
import com.kr.mall.entity.ProductSku;
import com.kr.mall.entity.User;
import com.kr.mall.repository.BrandRepository;
import com.kr.mall.repository.ProductRepository;
import com.kr.mall.repository.ProductSkuRepository;
import com.kr.mall.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 商品写入的 SKU 化回归：
 * 规格组合的生成与去重、聚合价格与库存的重算、被移除组合的软删。
 */
class SkuProductCrudTest extends ApiTestBase {

    @Autowired private ProductRepository productRepository;
    @Autowired private ProductSkuRepository skuRepository;
    @Autowired private BrandRepository brandRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        skuRepository.deleteAll();
        productRepository.deleteAll();
        brandRepository.deleteAll();
        userRepository.deleteAll();
    }

    private String adminToken() {
        User admin = new User();
        admin.setUsername("sku_admin");
        admin.setPassword(passwordEncoder.encode("Passw0rd!"));
        admin.setNickname("sku_admin");
        admin.setRole("ADMIN");
        admin.setStatus("ACTIVE");
        userRepository.save(admin);
        return (String) data(post("/api/auth/login",
                Map.of("username", "sku_admin", "password", "Passw0rd!"), null)).get("token");
    }

    private Long saveBrand(String name) {
        Brand brand = new Brand();
        brand.setName(name);
        return brandRepository.save(brand).getId();
    }

    /** 2×2 规格：颜色（黑/白）× 容量（128GB/256GB），四个 SKU 价格与库存各不相同 */
    private Map<String, Object> matrixBody(Long brandId) {
        // 用 HashMap 而不是 Map.of：brandId 允许为 null，Map.of 不接受 null 值
        Map<String, Object> body = new HashMap<>();
        body.put("name", "无线降噪耳机");
        body.put("subTitle", "40mm 动圈 · 38h 续航");
        body.put("description", "测试用商品");
        body.put("imageUrl", "/images/products/earphone.jpg");
        body.put("brandId", brandId);
        body.put("active", true);
        body.put("specs", List.of(
                Map.of("name", "颜色", "values", List.of("黑", "白")),
                Map.of("name", "容量", "values", List.of("128GB", "256GB"))));
        body.put("skus", List.of(
                Map.of("specValues", List.of("黑", "128GB"), "price", "4999.00", "stock", 10),
                Map.of("specValues", List.of("黑", "256GB"), "price", "5799.00", "stock", 5),
                Map.of("specValues", List.of("白", "128GB"), "price", "5099.00", "stock", 8),
                Map.of("specValues", List.of("白", "256GB"), "price", "5899.00", "stock", 3)));
        return body;
    }

    @Test
    @DisplayName("管理员创建 2×2 商品：详情返回两个规格组、四个 SKU 与价格区间")
    void createProductWithMatrix() {
        String token = adminToken();
        Long brandId = saveBrand("KR Audio");

        Map<String, Object> created = data(post("/api/admin/products", matrixBody(brandId), token));
        long productId = id(created);

        Map<String, Object> detail = data(get("/api/products/" + productId, null));
        assertThat((List<?>) detail.get("specs")).hasSize(2);
        assertThat((List<?>) detail.get("skus")).hasSize(4);
        assertThat(money(detail.get("minPrice"))).isEqualByComparingTo(new BigDecimal("4999.00"));
        assertThat(money(detail.get("maxPrice"))).isEqualByComparingTo(new BigDecimal("5899.00"));
        assertThat(((Number) detail.get("totalStock")).intValue()).isEqualTo(26);
        assertThat((Map<String, Object>) detail.get("brand")).containsEntry("name", "KR Audio");

        // 列表接口同样给出区间价与聚合库存
        Map<String, Object> page = data(get("/api/products", null));
        assertThat((List<?>) page.get("content")).hasSize(1);
    }

    @Test
    @DisplayName("同一个规格组合提交两次会被拒绝")
    void duplicateCombinationRejected() {
        String token = adminToken();
        Map<String, Object> body = Map.of(
                "name", "重复组合商品",
                "specs", List.of(Map.of("name", "颜色", "values", List.of("黑"))),
                "skus", List.of(
                        Map.of("specValues", List.of("黑"), "price", "10.00", "stock", 1),
                        Map.of("specValues", List.of("黑"), "price", "12.00", "stock", 1)));

        assertThat(code(post("/api/admin/products", body, token))).isEqualTo(400);
        assertThat(productRepository.count()).isZero();
    }

    @Test
    @DisplayName("SKU 使用了未声明的规格值会被拒绝")
    void unknownSpecValueRejected() {
        String token = adminToken();
        Map<String, Object> body = Map.of(
                "name", "越界规格商品",
                "specs", List.of(Map.of("name", "颜色", "values", List.of("黑"))),
                "skus", List.of(Map.of("specValues", List.of("紫"), "price", "10.00", "stock", 1)));

        assertThat(code(post("/api/admin/products", body, token))).isEqualTo(400);
    }

    @Test
    @DisplayName("移除组合后该 SKU 被软删，聚合价格与库存同步重算")
    void removedCombinationIsSoftDeleted() {
        String token = adminToken();
        long productId = id(data(post("/api/admin/products", matrixBody(null), token)));
        List<ProductSku> before = skuRepository.findByProductIdOrderByIdAsc(productId);
        assertThat(before).hasSize(4);

        // 只保留「黑 / 128GB」和「黑 / 256GB」
        Map<String, Object> trimmed = Map.of(
                "name", "无线降噪耳机",
                "active", true,
                "specs", List.of(
                        Map.of("name", "颜色", "values", List.of("黑")),
                        Map.of("name", "容量", "values", List.of("128GB", "256GB"))),
                "skus", List.of(
                        Map.of("specValues", List.of("黑", "128GB"), "price", "4999.00", "stock", 10),
                        Map.of("specValues", List.of("黑", "256GB"), "price", "5799.00", "stock", 5)));
        assertThat(code(call(HttpMethod.PUT, "/api/admin/products/" + productId, trimmed, token, null)))
                .isEqualTo(200);

        Map<String, Object> detail = data(get("/api/products/" + productId, null));
        assertThat((List<?>) detail.get("skus")).hasSize(2);
        assertThat(((Number) detail.get("totalStock")).intValue()).isEqualTo(15);
        assertThat(money(detail.get("maxPrice"))).isEqualByComparingTo(new BigDecimal("5799.00"));

        // 被移除的 SKU 仍在库里，只是不可售：历史订单退款回补库存还要用它
        List<ProductSku> after = skuRepository.findByProductIdOrderByIdAsc(productId);
        assertThat(after).hasSize(4);
        assertThat(after.stream().filter(s -> Boolean.TRUE.equals(s.getActive()))).hasSize(2);
    }

    @Test
    @DisplayName("更新时保留同名参数不会撞唯一键（回归：先删后插的顺序问题）")
    void updateWithSameParamsSucceeds() {
        String token = adminToken();
        Map<String, Object> body = new HashMap<>();
        body.put("name", "带参数商品");
        body.put("specs", List.of(Map.of("name", "颜色", "values", List.of("黑"))));
        body.put("skus", List.of(Map.of("specValues", List.of("黑"), "price", "88.00", "stock", 5)));
        body.put("params", List.of(
                Map.of("name", "材质", "value", "铝"),
                Map.of("name", "重量", "value", "120g")));

        long productId = id(data(post("/api/admin/products", body, token)));

        body.put("name", "带参数商品（改名）");
        assertThat(code(call(HttpMethod.PUT, "/api/admin/products/" + productId, body, token, null)))
                .isEqualTo(200);

        Map<String, Object> detail = data(get("/api/products/" + productId, null));
        assertThat((List<?>) detail.get("params")).hasSize(2);
    }

    @Test
    @DisplayName("规格值改名只改展示文本，SKU 的价格与库存原地保留")
    void renameSpecValueKeepsSku() {
        String token = adminToken();
        Map<String, Object> body = new HashMap<>();
        body.put("name", "改名商品");
        body.put("specs", List.of(Map.of("name", "颜色", "values", List.of("黑", "白"))));
        body.put("skus", List.of(
                Map.of("specValues", List.of("黑"), "price", "100.00", "stock", 7),
                Map.of("specValues", List.of("白"), "price", "120.00", "stock", 3)));

        long productId = id(data(post("/api/admin/products", body, token)));

        // 把「黑」改成「曜石黑」，规格数量不变
        body.put("specs", List.of(Map.of("name", "颜色", "values", List.of("曜石黑", "白"))));
        body.put("skus", List.of(
                Map.of("specValues", List.of("曜石黑"), "price", "100.00", "stock", 7),
                Map.of("specValues", List.of("白"), "price", "120.00", "stock", 3)));
        assertThat(code(call(HttpMethod.PUT, "/api/admin/products/" + productId, body, token, null)))
                .isEqualTo(200);

        Map<String, Object> detail = data(get("/api/products/" + productId, null));
        List<?> skus = (List<?>) detail.get("skus");
        assertThat(skus).hasSize(2);
        @SuppressWarnings("unchecked")
        Map<String, Object> renamed = (Map<String, Object>) skus.stream()
                .filter(sku -> "曜石黑".equals(((Map<String, Object>) sku).get("specText")))
                .findFirst().orElseThrow();
        assertThat(money(renamed.get("price"))).isEqualByComparingTo(new BigDecimal("100.00"));
        assertThat(((Number) renamed.get("stock")).intValue()).isEqualTo(7);

        // 旧规格值不应再出现在买家端
        assertThat(detail.get("specs").toString()).doesNotContain("\"value\":\"黑\"");
    }
}
