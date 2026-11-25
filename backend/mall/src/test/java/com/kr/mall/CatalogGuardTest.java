package com.kr.mall;

import com.kr.mall.entity.Address;
import com.kr.mall.entity.User;
import com.kr.mall.repository.AddressRepository;
import com.kr.mall.repository.BrandRepository;
import com.kr.mall.repository.CartItemRepository;
import com.kr.mall.repository.CategoryRepository;
import com.kr.mall.repository.OrderRepository;
import com.kr.mall.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 目录与商品的删除/迁移保护：
 * 有订单的商品不能删、有子分类的分类不能挂到别处、品牌停用不能反过来卡住存量商品。
 */
class CatalogGuardTest extends ApiTestBase {

    @Autowired private UserRepository userRepository;
    @Autowired private AddressRepository addressRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private CartItemRepository cartItemRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private BrandRepository brandRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private String adminToken;
    private String buyerToken;

    @BeforeEach
    void setUp() {
        cartItemRepository.deleteAll();
        orderRepository.deleteAll();
        addressRepository.deleteAll();
        productSkuRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        brandRepository.deleteAll();
        userRepository.deleteAll();

        User admin = new User();
        admin.setUsername("guard_admin");
        admin.setPassword(passwordEncoder.encode("Passw0rd!"));
        admin.setNickname("guard_admin");
        admin.setRole("ADMIN");
        admin.setStatus("ACTIVE");
        userRepository.save(admin);

        User buyer = new User();
        buyer.setUsername("guard_buyer");
        buyer.setPassword(passwordEncoder.encode("Passw0rd!"));
        buyer.setNickname("guard_buyer");
        buyer.setRole("USER");
        buyer.setStatus("ACTIVE");
        buyer = userRepository.save(buyer);

        Address address = new Address();
        address.setUserId(buyer.getId());
        address.setReceiver("张三");
        address.setPhone("13800000000");
        address.setDetail("测试地址");
        address.setIsDefault(true);
        addressRepository.save(address);

        adminToken = login("guard_admin");
        buyerToken = login("guard_buyer");
    }

    private String login(String username) {
        return (String) data(post("/api/auth/login",
                Map.of("username", username, "password", "Passw0rd!"), null)).get("token");
    }

    private Map<String, Object> productBody(String name) {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("active", true);
        body.put("specs", List.of(Map.of("name", "规格", "values", List.of("标准"))));
        body.put("skus", List.of(Map.of("specValues", List.of("标准"), "price", "50.00", "stock", 10)));
        return body;
    }

    @Test
    @DisplayName("有历史订单的商品不能删除，只能下架")
    void deleteProductWithOrderRejected() {
        long productId = id(data(post("/api/admin/products", productBody("被买过的商品"), adminToken)));

        Long skuId = singleSkuId(productId);
        assertThat(code(post("/api/cart", Map.of("skuId", skuId, "quantity", 1), buyerToken)))
                .isEqualTo(200);
        Long addressId = addressRepository.findAll().get(0).getId();
        Map<String, Object> checkout = call(HttpMethod.POST, "/api/orders/checkout",
                Map.of("addressId", addressId), buyerToken, UUID.randomUUID().toString());
        assertThat(code(checkout)).isEqualTo(200);

        assertThat(code(call(HttpMethod.DELETE, "/api/admin/products/" + productId,
                null, adminToken, null))).isEqualTo(409);
        assertThat(productRepository.existsById(productId)).isTrue();
    }

    @Test
    @DisplayName("有子分类的一级分类不能被挂到其它分类下")
    void reparentCategoryWithChildrenRejected() {
        Map<String, Object> rootA = data(post("/api/admin/categories",
                Map.of("name", "频道 A", "slug", "chan-a", "sort", 1), adminToken));
        Map<String, Object> rootB = data(post("/api/admin/categories",
                Map.of("name", "频道 B", "slug", "chan-b", "sort", 2), adminToken));

        post("/api/admin/categories", Map.of(
                "name", "子分类", "slug", "chan-a-child", "parentId", rootA.get("id")), adminToken);

        Map<String, Object> body = Map.of(
                "name", "频道 A", "slug", "chan-a", "parentId", rootB.get("id"), "sort", 1);
        assertThat(code(call(HttpMethod.PUT, "/api/admin/categories/" + rootA.get("id"),
                body, adminToken, null))).isEqualTo(409);
    }

    @Test
    @DisplayName("品牌停用后，存量商品仍可保存（只拦新挂载）")
    void deactivatedBrandStillAllowsEditingExistingProduct() {
        Map<String, Object> brand = data(post("/api/admin/brands",
                Map.of("name", "GUARD 品牌", "status", "ACTIVE"), adminToken));

        Map<String, Object> body = productBody("挂品牌的商品");
        body.put("brandId", brand.get("id"));
        long productId = id(data(post("/api/admin/products", body, adminToken)));

        // 停用品牌
        assertThat(code(call(HttpMethod.PUT, "/api/admin/brands/" + brand.get("id"),
                Map.of("name", "GUARD 品牌", "status", "INACTIVE"), adminToken, null))).isEqualTo(200);

        body.put("name", "挂品牌的商品（改价）");
        body.put("skus", List.of(Map.of("specValues", List.of("标准"), "price", "60.00", "stock", 10)));
        assertThat(code(call(HttpMethod.PUT, "/api/admin/products/" + productId,
                body, adminToken, null))).isEqualTo(200);
    }
}
