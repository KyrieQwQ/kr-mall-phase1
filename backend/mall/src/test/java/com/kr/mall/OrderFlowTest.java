package com.kr.mall;

import com.kr.mall.entity.*;
import com.kr.mall.repository.*;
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
 * 下单主链路回归：金额重算、库存不足回滚、幂等、取消回补、状态机约束。
 * <p>
 * 每个用例前重建数据，互不影响。
 */
class OrderFlowTest extends ApiTestBase {

    @Autowired private OrderRepository orderRepository;
    @Autowired private CartItemRepository cartItemRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private AddressRepository addressRepository;
    @Autowired private CouponRepository couponRepository;
    @Autowired private UserCouponRepository userCouponRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private User buyer;
    private Address address;
    private Product productA;      // 店铺 1，单价 89.00，库存 10
    private Product productB;      // 店铺 2，单价 10.00，库存 1（用于制造库存不足）
    private UserCoupon userCoupon;
    private String token;

    @BeforeEach
    void setUp() {
        orderRepository.deleteAll();
        cartItemRepository.deleteAll();
        userCouponRepository.deleteAll();
        couponRepository.deleteAll();
        addressRepository.deleteAll();
        productRepository.deleteAll();
        userRepository.deleteAll();

        buyer = new User();
        buyer.setUsername("buyer");
        buyer.setPassword(passwordEncoder.encode("Passw0rd!"));
        buyer.setNickname("买家");
        buyer.setRole("USER");
        buyer.setStatus("ACTIVE");
        buyer = userRepository.save(buyer);

        address = new Address();
        address.setUserId(buyer.getId());
        address.setReceiver("张三");
        address.setPhone("13800000000");
        address.setDetail("测试地址 1 号");
        address.setIsDefault(true);
        address = addressRepository.save(address);

        productA = saveProduct("毛绒玩偶", "89.00", 10, 1L);
        productB = saveProduct("二店小物", "10.00", 1, 2L);

        Coupon coupon = new Coupon();
        coupon.setName("满0减5");
        coupon.setMinAmount(new BigDecimal("0"));
        coupon.setDiscountAmount(new BigDecimal("5"));
        coupon.setTotalCount(100);
        coupon.setRemainCount(100);
        coupon = couponRepository.save(coupon);

        UserCoupon uc = new UserCoupon();
        uc.setUserId(buyer.getId());
        uc.setCouponId(coupon.getId());
        userCoupon = userCouponRepository.save(uc);

        token = (String) data(post("/api/auth/login",
                Map.of("username", "buyer", "password", "Passw0rd!"), null)).get("token");
    }

    // ------------------------------------------------------------------ 工具

    private Product saveProduct(String name, String price, int stock, Long shopId) {
        Product p = new Product();
        p.setName(name);
        p.setPrice(new BigDecimal(price));
        p.setStock(stock);
        p.setShopId(shopId);
        p.setActive(true);
        return productRepository.save(p);
    }

    private void addToCart(Long productId, int quantity) {
        Map<String, Object> body = new HashMap<>();
        body.put("productId", productId);
        body.put("quantity", quantity);
        assertThat(code(post("/api/cart", body, token))).isEqualTo(200);
    }

    private Map<String, Object> checkout(Long couponId, String requestId) {
        Map<String, Object> body = new HashMap<>();
        body.put("addressId", address.getId());
        if (couponId != null) {
            body.put("userCouponId", couponId);
        }
        return call(org.springframework.http.HttpMethod.POST, "/api/orders/checkout", body, token, requestId);
    }

    private int stockOf(Product product) {
        return productRepository.findById(product.getId()).orElseThrow().getStock();
    }

    private String couponStatus() {
        return userCouponRepository.findById(userCoupon.getId()).orElseThrow().getStatus();
    }

    private String newRequestId() {
        return UUID.randomUUID().toString();
    }

    /** 结算返回的是整批订单（按店铺拆单），测试断言默认取第一笔 */
    @SuppressWarnings("unchecked")
    private Map<String, Object> firstOrder(Map<String, Object> response) {
        Object orders = data(response).get("orders");
        if (!(orders instanceof List<?> list) || list.isEmpty()) {
            throw new AssertionError("结算响应中没有订单：" + response);
        }
        return (Map<String, Object>) list.get(0);
    }

    // ------------------------------------------------------------------ 用例

    @Test
    @DisplayName("下单金额由后端重算：89×2 − 5 = 173，且订单为待支付")
    void checkout_recalculatesAmount_andCreatesPendingOrder() {
        addToCart(productA.getId(), 2);

        Map<String, Object> response = checkout(userCoupon.getId(), newRequestId());

        assertThat(code(response)).isEqualTo(200);
        Map<String, Object> order = firstOrder(response);
        assertThat(money(order.get("totalAmount"))).isEqualByComparingTo("173.00");
        assertThat(money(order.get("discountAmount"))).isEqualByComparingTo("5.00");
        assertThat(order.get("status")).isEqualTo("PENDING");
        assertThat(stockOf(productA)).isEqualTo(8);
        assertThat(cartItemRepository.findByUserIdOrderByIdAsc(buyer.getId())).isEmpty();
    }

    @Test
    @DisplayName("前端传入的金额字段被忽略，不影响实付")
    void checkout_ignoresClientSuppliedAmount() {
        addToCart(productA.getId(), 1);

        Map<String, Object> body = new HashMap<>();
        body.put("addressId", address.getId());
        body.put("totalAmount", "0.01");
        body.put("discountAmount", "9999");
        Map<String, Object> response = call(org.springframework.http.HttpMethod.POST,
                "/api/orders/checkout", body, token, newRequestId());

        assertThat(code(response)).isEqualTo(200);
        assertThat(money(firstOrder(response).get("totalAmount"))).isEqualByComparingTo("89.00");
    }

    @Test
    @DisplayName("任一店铺库存不足时整体回滚：库存/订单/购物车/优惠券都不变")
    void checkout_rollsBackEverything_whenAnyShopOutOfStock() {
        addToCart(productA.getId(), 2);   // 店铺 1，库存充足
        addToCart(productB.getId(), 5);   // 店铺 2，库存只有 1
        int stockBefore = stockOf(productA);

        Map<String, Object> response = checkout(userCoupon.getId(), newRequestId());

        assertThat(code(response)).isEqualTo(409);
        assertThat(stockOf(productA)).isEqualTo(stockBefore);
        assertThat(stockOf(productB)).isEqualTo(1);
        assertThat(orderRepository.count()).isZero();
        assertThat(cartItemRepository.findByUserIdOrderByIdAsc(buyer.getId())).hasSize(2);
        assertThat(couponStatus()).isEqualTo("UNUSED");
    }

    @Test
    @DisplayName("同一 X-Request-Id 重复提交只生成一笔订单，且不会重复扣库存")
    void checkout_isIdempotent_forSameRequestId() {
        addToCart(productA.getId(), 1);
        String requestId = newRequestId();

        Map<String, Object> first = checkout(null, requestId);
        Map<String, Object> second = checkout(null, requestId);

        assertThat(code(first)).isEqualTo(200);
        assertThat(code(second)).isEqualTo(200);
        assertThat(id(firstOrder(second))).isEqualTo(id(firstOrder(first)));
        assertThat(orderRepository.count()).isEqualTo(1);
        assertThat(stockOf(productA)).isEqualTo(9);   // 只扣一次
    }

    @Test
    @DisplayName("取消订单回补库存并退回优惠券；重复取消不会二次回补")
    void cancel_restoresStockAndCoupon_exactlyOnce() {
        addToCart(productA.getId(), 2);
        int stockBefore = stockOf(productA);
        long orderId = id(firstOrder(checkout(userCoupon.getId(), newRequestId())));
        assertThat(stockOf(productA)).isEqualTo(stockBefore - 2);

        Map<String, Object> cancelled = post("/api/orders/" + orderId + "/cancel", null, token);
        assertThat(code(cancelled)).isEqualTo(200);
        assertThat(data(cancelled).get("status")).isEqualTo("CANCELLED");
        assertThat(stockOf(productA)).isEqualTo(stockBefore);
        assertThat(couponStatus()).isEqualTo("UNUSED");

        Map<String, Object> again = post("/api/orders/" + orderId + "/cancel", null, token);
        assertThat(code(again)).isEqualTo(409);
        assertThat(stockOf(productA)).isEqualTo(stockBefore);   // 没有被回补两次
    }

    @Test
    @DisplayName("已支付订单不能取消")
    void paidOrder_cannotBeCancelled() {
        addToCart(productA.getId(), 1);
        long orderId = id(firstOrder(checkout(null, newRequestId())));

        assertThat(code(post("/api/orders/pay/" + orderId, null, token))).isEqualTo(200);

        Map<String, Object> cancel = post("/api/orders/" + orderId + "/cancel", null, token);
        assertThat(code(cancel)).isEqualTo(409);
    }

    @Test
    @DisplayName("拆单场景：只取消其中一单不退券，整批取消后才退")
    void multiShopCoupon_returnedOnlyWhenWholeBatchCancelled() {
        addToCart(productA.getId(), 1);
        addToCart(productB.getId(), 1);
        String requestId = newRequestId();

        assertThat(code(checkout(userCoupon.getId(), requestId))).isEqualTo(200);
        assertThat(orderRepository.count()).isEqualTo(2);

        List<Order> batch = orderRepository.findAll().stream()
                .filter(o -> requestId.equals(o.getCheckoutNo()))
                .toList();
        assertThat(batch).hasSize(2);

        assertThat(code(post("/api/orders/" + batch.get(0).getId() + "/cancel", null, token))).isEqualTo(200);
        assertThat(couponStatus()).isEqualTo("USED");   // 还有一单在用这张券

        assertThat(code(post("/api/orders/" + batch.get(1).getId() + "/cancel", null, token))).isEqualTo(200);
        assertThat(couponStatus()).isEqualTo("UNUSED"); // 整批取消后释放
    }
}
