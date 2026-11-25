package com.kr.mall;

import com.kr.mall.entity.Product;
import com.kr.mall.entity.Shop;
import com.kr.mall.entity.User;
import com.kr.mall.repository.CartItemRepository;
import com.kr.mall.repository.ProductRepository;
import com.kr.mall.repository.ShopRepository;
import com.kr.mall.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 购物车快照回归：店铺名随快照返回，前端不用为每条明细再查一次店铺。
 */
class CartFlowTest extends ApiTestBase {

    @Autowired private CartItemRepository cartItemRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private ShopRepository shopRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private String token;

    @BeforeEach
    void setUp() {
        cartItemRepository.deleteAll();
        productRepository.deleteAll();
        shopRepository.deleteAll();
        userRepository.deleteAll();

        User user = new User();
        user.setUsername("cart_user");
        user.setPassword(passwordEncoder.encode("Passw0rd!"));
        user.setNickname("购物车用户");
        user.setRole("USER");
        user.setStatus("ACTIVE");
        userRepository.save(user);

        token = (String) data(post("/api/auth/login",
                Map.of("username", "cart_user", "password", "Passw0rd!"), null)).get("token");
    }

    private Product saveProduct(String name, Long shopId) {
        Product product = new Product();
        product.setName(name);
        product.setPrice(new BigDecimal("19.90"));
        product.setStock(10);
        product.setShopId(shopId);
        product.setActive(true);
        return productRepository.save(product);
    }

    private Shop saveShop(String name) {
        Shop shop = new Shop();
        shop.setName(name);
        shop.setStatus("ACTIVE");
        return shopRepository.save(shop);
    }

    private void addToCart(Long productId) {
        Map<String, Object> body = new HashMap<>();
        body.put("productId", productId);
        body.put("quantity", 1);
        assertThat(code(post("/api/cart", body, token))).isEqualTo(200);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> cartSnapshots() {
        Map<String, Object> response = get("/api/cart", token);
        assertThat(code(response)).isEqualTo(200);
        return (List<Map<String, Object>>) response.get("data");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> productOf(Map<String, Object> item) {
        return (Map<String, Object>) item.get("product");
    }

    @Test
    @DisplayName("平台商品快照店铺名为「平台自营」，商家商品为店铺名")
    void snapshot_includesShopName() {
        Shop shop = saveShop("小KR店");
        Product platform = saveProduct("平台商品", null);
        Product merchant = saveProduct("商家商品", shop.getId());

        addToCart(platform.getId());
        addToCart(merchant.getId());

        Map<Long, String> names = new HashMap<>();
        for (Map<String, Object> item : cartSnapshots()) {
            Map<String, Object> product = productOf(item);
            names.put(((Number) product.get("id")).longValue(),
                    (String) product.get("shopName"));
        }

        assertThat(names.get(platform.getId())).isEqualTo("平台自营");
        assertThat(names.get(merchant.getId())).isEqualTo("小KR店");
    }

    @Test
    @DisplayName("商品被删除后条目仍返回，标记不可用且店铺名为空")
    void snapshot_handlesDeletedProduct() {
        Product product = saveProduct("将被删除", null);
        addToCart(product.getId());
        productRepository.deleteById(product.getId());

        Map<String, Object> item = cartSnapshots().get(0);
        Map<String, Object> snapshot = productOf(item);
        assertThat(snapshot.get("name")).isEqualTo("商品已下架");
        assertThat(snapshot.get("available")).isEqualTo(false);
        assertThat(snapshot.get("shopName")).isNull();
    }
}
