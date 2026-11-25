package com.kr.mall;

import com.kr.mall.entity.Address;
import com.kr.mall.entity.Product;
import com.kr.mall.entity.ProductSku;
import com.kr.mall.entity.ProductSpecGroup;
import com.kr.mall.entity.ProductSpecValue;
import com.kr.mall.entity.User;
import com.kr.mall.repository.AddressRepository;
import com.kr.mall.repository.CartItemRepository;
import com.kr.mall.repository.OrderRepository;
import com.kr.mall.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 下单链路的 SKU 化回归：扣减只作用于被买的那一个规格，取消后精确回补，
 * 单个规格库存不足时整单回滚。
 */
class SkuOrderFlowTest extends ApiTestBase {

    @Autowired private UserRepository userRepository;
    @Autowired private AddressRepository addressRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private CartItemRepository cartItemRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Product product;
    private ProductSku black;
    private ProductSku white;
    private Address address;
    private String token;

    @BeforeEach
    void setUp() {
        cartItemRepository.deleteAll();
        orderRepository.deleteAll();
        addressRepository.deleteAll();
        productSkuRepository.deleteAll();
        productRepository.deleteAll();
        userRepository.deleteAll();

        User buyer = new User();
        buyer.setUsername("sku_buyer");
        buyer.setPassword(passwordEncoder.encode("Passw0rd!"));
        buyer.setNickname("sku_buyer");
        buyer.setRole("USER");
        buyer.setStatus("ACTIVE");
        buyer = userRepository.save(buyer);

        address = new Address();
        address.setUserId(buyer.getId());
        address.setReceiver("张三");
        address.setPhone("13800000000");
        address.setDetail("测试地址");
        address.setIsDefault(true);
        address = addressRepository.save(address);

        product = saveTwoSkuProduct();
        List<ProductSku> skus = productSkuRepository.findByProductIdOrderByIdAsc(product.getId());
        black = skus.get(0);
        white = skus.get(1);

        token = (String) data(post("/api/auth/login",
                Map.of("username", "sku_buyer", "password", "Passw0rd!"), null)).get("token");
    }

    /** 一个商品两个规格：黑（10 件，89 元）、白（1 件，99 元） */
    private Product saveTwoSkuProduct() {
        Product p = new Product();
        p.setName("双规格商品");
        p.setShopId(1L);
        p.setActive(true);
        p.setMinPrice(new BigDecimal("89.00"));
        p.setMaxPrice(new BigDecimal("99.00"));
        p.setTotalStock(11);
        p = productRepository.save(p);

        ProductSpecGroup group = new ProductSpecGroup();
        group.setProductId(p.getId());
        group.setName("颜色");
        group.setSort(0);
        group = productSpecGroupRepository.save(group);

        ProductSpecValue blackValue = saveValue(group.getId(), p.getId(), "黑", 0);
        ProductSpecValue whiteValue = saveValue(group.getId(), p.getId(), "白", 1);

        saveSku(p.getId(), blackValue, "黑", "89.00", 10);
        saveSku(p.getId(), whiteValue, "白", "99.00", 1);
        return p;
    }

    private ProductSpecValue saveValue(Long groupId, Long productId, String value, int sort) {
        ProductSpecValue v = new ProductSpecValue();
        v.setGroupId(groupId);
        v.setProductId(productId);
        v.setValue(value);
        v.setSort(sort);
        return productSpecValueRepository.save(v);
    }

    private void saveSku(Long productId, ProductSpecValue value, String specText,
                         String price, int stock) {
        ProductSku sku = new ProductSku();
        sku.setProductId(productId);
        sku.setSpecKey(String.valueOf(value.getId()));
        sku.setSpecText(specText);
        sku.setPrice(new BigDecimal(price));
        sku.setStock(stock);
        sku.setActive(true);
        sku.setSpecValueIds(new LinkedHashSet<>(List.of(value.getId())));
        productSkuRepository.save(sku);
    }

    private void addToCart(Long skuId, int quantity) {
        assertThat(code(post("/api/cart", Map.of("skuId", skuId, "quantity", quantity), token)))
                .isEqualTo(200);
    }

    private int stockOf(Long skuId) {
        return productSkuRepository.findById(skuId).orElseThrow().getStock();
    }

    private Map<String, Object> checkout(String requestId) {
        return call(HttpMethod.POST, "/api/orders/checkout", Map.of("addressId", address.getId()),
                token, requestId == null ? UUID.randomUUID().toString() : requestId);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> checkoutOrders() {
        Map<String, Object> response = checkout(null);
        assertThat(code(response)).isEqualTo(200);
        return (List<Map<String, Object>>) data(response).get("orders");
    }

    @Test
    @DisplayName("两个规格各买：只扣对应 SKU 的库存，订单明细带规格文本")
    void checkoutDeductsOnlyChosenSku() {
        addToCart(black.getId(), 2);
        addToCart(white.getId(), 1);

        List<Map<String, Object>> orders = checkoutOrders();
        assertThat(orders).hasSize(1);
        assertThat(stockOf(black.getId())).isEqualTo(8);
        assertThat(stockOf(white.getId())).isZero();
        // 商品聚合库存同步减 3
        assertThat(productRepository.findById(product.getId()).orElseThrow().getTotalStock())
                .isEqualTo(8);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) orders.get(0).get("items");
        assertThat(items).hasSize(2);
        assertThat(items).extracting(item -> item.get("skuSpecText"))
                .containsExactlyInAnyOrder("黑", "白");
    }

    @Test
    @DisplayName("取消订单后两个规格的库存精确回补")
    void cancelRestoresEachSku() {
        addToCart(black.getId(), 2);
        addToCart(white.getId(), 1);
        long orderId = id(checkoutOrders().get(0));

        assertThat(stockOf(black.getId())).isEqualTo(8);
        assertThat(stockOf(white.getId())).isZero();

        assertThat(code(post("/api/orders/" + orderId + "/cancel", null, token))).isEqualTo(200);
        assertThat(stockOf(black.getId())).isEqualTo(10);
        assertThat(stockOf(white.getId())).isEqualTo(1);
    }

    @Test
    @DisplayName("某个规格库存不足时整单回滚，另一规格的库存不变")
    void insufficientSkuRollsBackWholeOrder() {
        addToCart(black.getId(), 2);
        addToCart(white.getId(), 5);   // 白只有 1 件

        assertThat(code(checkout(null))).isEqualTo(409);
        assertThat(stockOf(black.getId())).isEqualTo(10);
        assertThat(stockOf(white.getId())).isEqualTo(1);
    }
}
