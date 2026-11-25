package com.kr.mall;

import com.kr.mall.entity.Address;
import com.kr.mall.entity.Category;
import com.kr.mall.entity.Product;
import com.kr.mall.entity.Shop;
import com.kr.mall.entity.User;
import com.kr.mall.repository.AddressRepository;
import com.kr.mall.repository.CartItemRepository;
import com.kr.mall.repository.CategoryRepository;
import com.kr.mall.repository.OrderRepository;
import com.kr.mall.repository.ProductRepository;
import com.kr.mall.repository.ShopRepository;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 后台越权与状态机边界回归：商家只能操作自己的数据，管理员不能绕过取消接口。
 */
class MerchantSecurityTest extends ApiTestBase {

    @Autowired private OrderRepository orderRepository;
    @Autowired private CartItemRepository cartItemRepository;
    @Autowired private AddressRepository addressRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private ShopRepository shopRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        orderRepository.deleteAll();
        cartItemRepository.deleteAll();
        addressRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        shopRepository.deleteAll();
        userRepository.deleteAll();
    }

    private Shop saveShop(String name) {
        Shop shop = new Shop();
        shop.setName(name);
        shop.setStatus("ACTIVE");
        return shopRepository.save(shop);
    }

    private User saveUser(String username, String role, Long shopId) {
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode("Passw0rd!"));
        user.setNickname(username);
        user.setRole(role);
        user.setStatus("ACTIVE");
        user.setShopId(shopId);
        return userRepository.save(user);
    }

    private Product saveProduct(String name, Long shopId) {
        Product product = new Product();
        product.setName(name);
        product.setPrice(new BigDecimal("29.90"));
        product.setStock(10);
        product.setShopId(shopId);
        product.setActive(true);
        return productRepository.save(product);
    }

    private String login(String username) {
        return (String) data(post("/api/auth/login",
                Map.of("username", username, "password", "Passw0rd!"), null)).get("token");
    }

    private Map<String, Object> productBody(String name) {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("description", "测试");
        body.put("active", true);
        // 商品价格与库存挂在 SKU 上：至少一个规格组 + 一个 SKU，否则请求在参数校验阶段就被拒
        body.put("specs", List.of(Map.of("name", "颜色", "values", List.of("黑"))));
        body.put("skus", List.of(Map.of("specValues", List.of("黑"),
                "price", "29.90", "stock", 10)));
        return body;
    }

    @Test
    @DisplayName("商家不能修改或删除其他店铺的商品")
    void merchant_cannotTouchOtherShopsProduct() {
        Shop shopA = saveShop("A 店");
        Shop shopB = saveShop("B 店");
        saveUser("merchant_a", "MERCHANT", shopA.getId());
        saveUser("merchant_b", "MERCHANT", shopB.getId());
        Product productB = saveProduct("B 店商品", shopB.getId());
        String tokenA = login("merchant_a");

        assertThat(code(call(HttpMethod.PUT,
                "/api/merchant/products/" + productB.getId(),
                productBody("改名"), tokenA, null))).isEqualTo(403);
        assertThat(code(call(HttpMethod.DELETE,
                "/api/merchant/products/" + productB.getId(),
                null, tokenA, null))).isEqualTo(403);

        assertThat(productRepository.findById(productB.getId()).orElseThrow().getName())
                .isEqualTo("B 店商品");
    }

    @Test
    @DisplayName("商家不能删除公共分类")
    void merchant_cannotDeletePublicCategory() {
        Shop shopA = saveShop("A 店");
        saveUser("merchant_a2", "MERCHANT", shopA.getId());
        Category publicCategory = categoryRepository.save(Category.of("公共分类", "📦", null));
        String tokenA = login("merchant_a2");

        assertThat(code(call(HttpMethod.DELETE,
                "/api/merchant/categories/" + publicCategory.getId(),
                null, tokenA, null))).isEqualTo(403);
        assertThat(categoryRepository.existsById(publicCategory.getId())).isTrue();
    }

    @Test
    @DisplayName("管理员不能把订单直接改成已取消")
    void admin_cannotForceCancel() {
        saveUser("admin_test", "ADMIN", null);
        User buyer = saveUser("buyer_test", "USER", null);
        Product product = saveProduct("商品", null);
        Address address = new Address();
        address.setUserId(buyer.getId());
        address.setReceiver("张三");
        address.setPhone("13800000000");
        address.setDetail("测试地址");
        address.setIsDefault(true);
        addressRepository.save(address);

        String buyerToken = login("buyer_test");
        assertThat(code(post("/api/cart",
                Map.of("productId", product.getId(), "quantity", 1), buyerToken))).isEqualTo(200);

        Map<String, Object> checkout = call(HttpMethod.POST, "/api/orders/checkout",
                Map.of("addressId", address.getId()), buyerToken, UUID.randomUUID().toString());
        assertThat(code(checkout)).isEqualTo(200);
        List<?> orders = (List<?>) data(checkout).get("orders");
        long orderId = ((Number) ((Map<?, ?>) orders.get(0)).get("id")).longValue();

        String adminToken = login("admin_test");
        assertThat(code(call(HttpMethod.PUT,
                "/api/admin/orders/" + orderId + "/status?status=CANCELLED",
                null, adminToken, null))).isEqualTo(400);
    }
}
