package com.kr.mall;

import com.kr.mall.entity.Address;
import com.kr.mall.entity.Product;
import com.kr.mall.entity.User;
import com.kr.mall.repository.AddressRepository;
import com.kr.mall.repository.CartItemRepository;
import com.kr.mall.repository.CouponRepository;
import com.kr.mall.repository.OrderRepository;
import com.kr.mall.repository.ProductRepository;
import com.kr.mall.repository.ReviewRepository;
import com.kr.mall.repository.UserCouponRepository;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 评价归属与可评价订单回归。
 * <p>
 * 覆盖：必须传订单、订单归属、订单状态、商品匹配、重复评价、统计字段、公开评价白名单。
 */
class ReviewFlowTest extends ApiTestBase {

    @Autowired private ReviewRepository reviewRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private CartItemRepository cartItemRepository;
    @Autowired private UserCouponRepository userCouponRepository;
    @Autowired private CouponRepository couponRepository;
    @Autowired private AddressRepository addressRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Product productA;
    private Product productB;
    private String alice;
    private String bob;
    private Long aliceOrderId;

    @BeforeEach
    void setUp() {
        reviewRepository.deleteAll();
        orderRepository.deleteAll();
        cartItemRepository.deleteAll();
        userCouponRepository.deleteAll();
        couponRepository.deleteAll();
        addressRepository.deleteAll();
        productRepository.deleteAll();
        userRepository.deleteAll();

        productA = saveProduct("可评价商品", "59.00");
        productB = saveProduct("另一件商品", "19.00");

        User userA = saveUser("review_alice");
        User userB = saveUser("review_bob");
        saveAddress(userA.getId());

        alice = login("review_alice");
        bob = login("review_bob");
        aliceOrderId = id(addToCartAndCheckout(alice, productA.getId()));
    }

    // ------------------------------------------------------------------ 工具

    private Product saveProduct(String name, String price) {
        Product product = new Product();
        product.setName(name);
        product.setPrice(new BigDecimal(price));
        product.setStock(10);
        product.setShopId(1L);
        product.setActive(true);
        return productRepository.save(product);
    }

    private User saveUser(String username) {
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode("Passw0rd!"));
        user.setNickname(username);
        user.setRole("USER");
        user.setStatus("ACTIVE");
        return userRepository.save(user);
    }

    private void saveAddress(Long userId) {
        Address address = new Address();
        address.setUserId(userId);
        address.setReceiver("张三");
        address.setPhone("13800000000");
        address.setDetail("测试地址 1 号");
        address.setIsDefault(true);
        addressRepository.save(address);
    }

    private String login(String username) {
        return (String) data(post("/api/auth/login",
                Map.of("username", username, "password", "Passw0rd!"), null)).get("token");
    }

    private void addToCart(String token, Long productId) {
        Map<String, Object> body = new HashMap<>();
        body.put("productId", productId);
        body.put("quantity", 1);
        assertThat(code(post("/api/cart", body, token))).isEqualTo(200);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> addToCartAndCheckout(String token, Long productId) {
        addToCart(token, productId);
        Long addressId = addressRepository.findAll().get(0).getId();
        Map<String, Object> response = call(org.springframework.http.HttpMethod.POST,
                "/api/orders/checkout", Map.of("addressId", addressId), token,
                UUID.randomUUID().toString());
        assertThat(code(response)).isEqualTo(200);
        return (Map<String, Object>) ((List<?>) data(response).get("orders")).get(0);
    }

    private void pay(String token, Long orderId) {
        assertThat(code(post("/api/orders/pay/" + orderId, null, token))).isEqualTo(200);
    }

    private Map<String, Object> review(String token, Long productId, Long orderId) {
        return review(token, productId, orderId, 5);
    }

    private Map<String, Object> review(String token, Long productId, Long orderId, int rating) {
        Map<String, Object> body = new HashMap<>();
        body.put("productId", productId);
        body.put("rating", rating);
        body.put("content", "很好用");
        if (orderId != null) {
            body.put("orderId", orderId);
        }
        return post("/api/user-actions/reviews", body, token);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> productDetail(Long productId) {
        Map<String, Object> response = get("/api/products/" + productId, null);
        assertThat(code(response)).isEqualTo(200);
        return (Map<String, Object>) response.get("data");
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> reviewableOrders(String token, Long productId) {
        Map<String, Object> response = get(
                "/api/user-actions/reviews/orders?productId=" + productId, token);
        assertThat(code(response)).isEqualTo(200);
        return (List<Map<String, Object>>) response.get("data");
    }

    // ------------------------------------------------------------------ 用例

    @Test
    @DisplayName("评价必须携带订单 ID")
    void add_rejectsMissingOrderId() {
        assertThat(code(review(alice, productA.getId(), null))).isEqualTo(400);
        assertThat(reviewRepository.count()).isZero();
    }

    @Test
    @DisplayName("不能评价别人的订单")
    void add_rejectsOtherUsersOrder() {
        assertThat(code(review(bob, productA.getId(), aliceOrderId))).isEqualTo(403);
        assertThat(reviewRepository.count()).isZero();
    }

    @Test
    @DisplayName("未支付订单不能评价")
    void add_rejectsUnpaidOrder() {
        assertThat(code(review(alice, productA.getId(), aliceOrderId))).isEqualTo(400);
        assertThat(reviewRepository.count()).isZero();
    }

    @Test
    @DisplayName("订单不含该商品时不能评价")
    void add_rejectsOrderWithoutProduct() {
        pay(alice, aliceOrderId);
        assertThat(code(review(alice, productB.getId(), aliceOrderId))).isEqualTo(400);
    }

    @Test
    @DisplayName("已支付订单可以评价一次，重复评价被拒绝")
    void add_acceptsPaidOrder_andRejectsDuplicate() {
        pay(alice, aliceOrderId);

        assertThat(code(review(alice, productA.getId(), aliceOrderId))).isEqualTo(200);
        assertThat(reviewRepository.count()).isEqualTo(1);

        assertThat(code(review(alice, productA.getId(), aliceOrderId))).isEqualTo(400);
        assertThat(reviewRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("可评价订单只返回已支付且未评价的订单；匿名访问返回 401")
    void reviewableOrders_returnsPaidOnly_andRequiresLogin() {
        List<Map<String, Object>> pending = reviewableOrders(alice, productA.getId());
        assertThat(pending).isEmpty();

        pay(alice, aliceOrderId);
        List<Map<String, Object>> paid = reviewableOrders(alice, productA.getId());
        assertThat(paid).hasSize(1);
        assertThat(((Number) paid.get(0).get("orderId")).longValue()).isEqualTo(aliceOrderId);
        assertThat(paid.get(0).get("productName")).isEqualTo("可评价商品");

        assertThat(code(review(alice, productA.getId(), aliceOrderId))).isEqualTo(200);
        assertThat(reviewableOrders(alice, productA.getId())).isEmpty();

        Map<String, Object> anonymous = get(
                "/api/user-actions/reviews/orders?productId=" + productA.getId(), null);
        assertThat(code(anonymous)).isEqualTo(401);
    }

    @Test
    @DisplayName("匿名仍可浏览商品评价列表")
    void publicReviewList_staysAnonymous() {
        pay(alice, aliceOrderId);
        review(alice, productA.getId(), aliceOrderId);

        Map<String, Object> response = get(
                "/api/user-actions/reviews/" + productA.getId(), null);
        assertThat(code(response)).isEqualTo(200);
    }

    @Test
    @DisplayName("商品详情返回评价数量与平均分")
    void productDetail_reportsReviewStats() {
        Map<String, Object> empty = productDetail(productA.getId());
        assertThat(((Number) empty.get("reviewCount")).longValue()).isZero();
        assertThat(empty.get("avgRating")).isNull();

        pay(alice, aliceOrderId);
        review(alice, productA.getId(), aliceOrderId, 5);

        Long secondOrder = id(addToCartAndCheckout(alice, productA.getId()));
        pay(alice, secondOrder);
        review(alice, productA.getId(), secondOrder, 3);

        Map<String, Object> stats = productDetail(productA.getId());
        assertThat(((Number) stats.get("reviewCount")).longValue()).isEqualTo(2);
        assertThat(((Number) stats.get("avgRating")).doubleValue()).isEqualTo(4.0);
    }
}
