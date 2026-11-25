package com.kr.mall;

import com.kr.mall.entity.Address;
import com.kr.mall.entity.Coupon;
import com.kr.mall.entity.Order;
import com.kr.mall.entity.Product;
import com.kr.mall.entity.Refund;
import com.kr.mall.entity.Shop;
import com.kr.mall.entity.User;
import com.kr.mall.entity.UserCoupon;
import com.kr.mall.repository.AddressRepository;
import com.kr.mall.repository.CartItemRepository;
import com.kr.mall.repository.CouponRepository;
import com.kr.mall.repository.OrderRepository;
import com.kr.mall.repository.ProductRepository;
import com.kr.mall.repository.RefundRepository;
import com.kr.mall.repository.ShopRepository;
import com.kr.mall.repository.UserCouponRepository;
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
 * 退款主链路回归：申请、商家/管理员审核、库存与优惠券回补、越权与状态约束。
 */
class RefundFlowTest extends ApiTestBase {

    @Autowired private RefundRepository refundRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private CartItemRepository cartItemRepository;
    @Autowired private UserCouponRepository userCouponRepository;
    @Autowired private CouponRepository couponRepository;
    @Autowired private AddressRepository addressRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private ShopRepository shopRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Shop shopA;
    private Shop shopB;
    private Product product;
    private Address address;
    private UserCoupon userCoupon;
    private String buyerToken;
    private String merchantAToken;
    private String merchantBToken;
    private String adminToken;
    private Long orderId;

    @BeforeEach
    void setUp() {
        refundRepository.deleteAll();
        orderRepository.deleteAll();
        cartItemRepository.deleteAll();
        userCouponRepository.deleteAll();
        couponRepository.deleteAll();
        addressRepository.deleteAll();
        productRepository.deleteAll();
        shopRepository.deleteAll();
        userRepository.deleteAll();

        shopA = saveShop("A 店");
        shopB = saveShop("B 店");
        User buyer = saveUser("refund_buyer", "USER", null);
        saveUser("refund_merchant_a", "MERCHANT", shopA.getId());
        saveUser("refund_merchant_b", "MERCHANT", shopB.getId());
        saveUser("refund_admin", "ADMIN", null);

        product = new Product();
        product.setName("可退款商品");
        product.setPrice(new BigDecimal("50.00"));
        product.setStock(10);
        product.setShopId(shopA.getId());
        product.setActive(true);
        product = productRepository.save(product);

        address = new Address();
        address.setUserId(buyer.getId());
        address.setReceiver("张三");
        address.setPhone("13800000000");
        address.setDetail("测试地址");
        address.setIsDefault(true);
        address = addressRepository.save(address);

        Coupon coupon = new Coupon();
        coupon.setName("满 0 减 5");
        coupon.setMinAmount(BigDecimal.ZERO);
        coupon.setDiscountAmount(new BigDecimal("5"));
        coupon.setTotalCount(100);
        coupon.setRemainCount(100);
        coupon = couponRepository.save(coupon);

        UserCoupon uc = new UserCoupon();
        uc.setUserId(buyer.getId());
        uc.setCouponId(coupon.getId());
        userCoupon = userCouponRepository.save(uc);

        buyerToken = login("refund_buyer");
        merchantAToken = login("refund_merchant_a");
        merchantBToken = login("refund_merchant_b");
        adminToken = login("refund_admin");

        orderId = placePaidOrder();
    }

    // ------------------------------------------------------------------ 工具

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

    private String login(String username) {
        return (String) data(post("/api/auth/login",
                Map.of("username", username, "password", "Passw0rd!"), null)).get("token");
    }

    @SuppressWarnings("unchecked")
    private Long placePaidOrder() {
        Map<String, Object> cart = new HashMap<>();
        cart.put("productId", product.getId());
        cart.put("quantity", 2);
        assertThat(code(post("/api/cart", cart, buyerToken))).isEqualTo(200);

        Map<String, Object> body = new HashMap<>();
        body.put("addressId", address.getId());
        body.put("userCouponId", userCoupon.getId());
        Map<String, Object> checkout = call(HttpMethod.POST, "/api/orders/checkout",
                body, buyerToken, UUID.randomUUID().toString());
        assertThat(code(checkout)).isEqualTo(200);
        long id = ((Number) ((Map<?, ?>) ((List<?>) data(checkout).get("orders")).get(0)).get("id"))
                .longValue();
        assertThat(code(post("/api/orders/pay/" + id, null, buyerToken))).isEqualTo(200);
        return id;
    }

    private Map<String, Object> applyRefund(Long id) {
        return post("/api/orders/" + id + "/refund", Map.of("reason", "不想要了"), buyerToken);
    }

    @SuppressWarnings("unchecked")
    private Long pendingRefundId(String token, String base) {
        Map<String, Object> page = get(base + "/refunds?status=PENDING", token);
        assertThat(code(page)).isEqualTo(200);
        List<Map<String, Object>> content =
                (List<Map<String, Object>>) data(page).get("content");
        assertThat(content).isNotEmpty();
        return ((Number) content.get(0).get("id")).longValue();
    }

    private Order order() {
        return orderRepository.findById(orderId).orElseThrow();
    }

    private Refund refund() {
        return refundRepository.findAll().get(0);
    }

    private int stock() {
        return productRepository.findById(product.getId()).orElseThrow().getStock();
    }

    private String couponStatus() {
        return userCouponRepository.findById(userCoupon.getId()).orElseThrow().getStatus();
    }

    private Map<String, Object> decide(String base, Long refundId, String action, String token) {
        return call(HttpMethod.PUT, base + "/refunds/" + refundId + "/" + action,
                Map.of("note", "已处理"), token, null);
    }

    // ------------------------------------------------------------------ 用例

    @Test
    @DisplayName("已支付订单申请退款后进入退款审核中")
    void apply_paidOrder_entersRefunding() {
        assertThat(code(applyRefund(orderId))).isEqualTo(200);
        assertThat(order().getStatus().name()).isEqualTo("REFUNDING");
        assertThat(refund().getStatus()).isEqualTo("PENDING");

        // 同一订单不能重复申请
        assertThat(code(applyRefund(orderId))).isEqualTo(409);
    }

    @Test
    @DisplayName("未支付订单不能申请退款")
    void apply_unpaidOrder_rejected() {
        Map<String, Object> cart = new HashMap<>();
        cart.put("productId", product.getId());
        cart.put("quantity", 1);
        assertThat(code(post("/api/cart", cart, buyerToken))).isEqualTo(200);
        Map<String, Object> checkout = call(HttpMethod.POST, "/api/orders/checkout",
                Map.of("addressId", address.getId()), buyerToken, UUID.randomUUID().toString());
        assertThat(code(checkout)).isEqualTo(200);
        long pendingId = ((Number) ((Map<?, ?>) ((List<?>) data(checkout).get("orders")).get(0)).get("id"))
                .longValue();

        assertThat(code(applyRefund(pendingId))).isEqualTo(409);
    }

    @Test
    @DisplayName("不能申请别人的订单退款")
    void apply_otherUsersOrder_forbidden() {
        assertThat(code(post("/api/orders/" + orderId + "/refund",
                Map.of("reason", "越权"), merchantAToken))).isEqualTo(403);
    }

    @Test
    @DisplayName("商家同意退款：订单变为已退款、库存回补、优惠券退回")
    void merchantApprove_restoresStockAndCoupon() {
        assertThat(code(applyRefund(orderId))).isEqualTo(200);
        assertThat(stock()).isEqualTo(8);
        assertThat(couponStatus()).isEqualTo("USED");

        Long refundId = pendingRefundId(merchantAToken, "/api/merchant");
        assertThat(code(decide("/api/merchant", refundId, "approve", merchantAToken))).isEqualTo(200);

        assertThat(order().getStatus().name()).isEqualTo("REFUNDED");
        assertThat(refund().getStatus()).isEqualTo("REFUNDED");
        assertThat(stock()).isEqualTo(10);
        assertThat(couponStatus()).isEqualTo("UNUSED");
    }

    @Test
    @DisplayName("商家拒绝退款：订单恢复已支付，库存与优惠券不变")
    void merchantReject_returnsToPaid() {
        assertThat(code(applyRefund(orderId))).isEqualTo(200);
        Long refundId = pendingRefundId(merchantAToken, "/api/merchant");

        assertThat(code(decide("/api/merchant", refundId, "reject", merchantAToken))).isEqualTo(200);

        assertThat(order().getStatus().name()).isEqualTo("PAID");
        assertThat(refund().getStatus()).isEqualTo("REJECTED");
        assertThat(stock()).isEqualTo(8);
        assertThat(couponStatus()).isEqualTo("USED");
    }

    @Test
    @DisplayName("商家不能处理其他店铺的退款申请")
    void merchant_cannotHandleOtherShopRefund() {
        assertThat(code(applyRefund(orderId))).isEqualTo(200);
        Long refundId = refund().getId();

        assertThat(code(decide("/api/merchant", refundId, "approve", merchantBToken))).isEqualTo(403);
        assertThat(order().getStatus().name()).isEqualTo("REFUNDING");
    }

    @Test
    @DisplayName("管理员可以处理退款；重复处理返回 409")
    void admin_canApprove_andRepeatRejected() {
        assertThat(code(applyRefund(orderId))).isEqualTo(200);
        Long refundId = pendingRefundId(adminToken, "/api/admin");

        assertThat(code(decide("/api/admin", refundId, "approve", adminToken))).isEqualTo(200);
        assertThat(order().getStatus().name()).isEqualTo("REFUNDED");

        assertThat(code(decide("/api/admin", refundId, "approve", adminToken))).isEqualTo(409);
        assertThat(stock()).isEqualTo(10);
    }

    @Test
    @DisplayName("管理员不能把订单状态直接改成退款中或已退款")
    void admin_cannotForceRefundStatus() {
        assertThat(code(call(HttpMethod.PUT,
                "/api/admin/orders/" + orderId + "/status?status=REFUNDED",
                null, adminToken, null))).isEqualTo(400);
        assertThat(order().getStatus().name()).isEqualTo("PAID");
    }

    // ------------------------------------------------------------------ 退货退款

    private void ship() {
        assertThat(code(call(HttpMethod.PUT, "/api/merchant/orders/" + orderId + "/ship",
                null, merchantAToken, null))).isEqualTo(200);
    }

    private void complete() {
        assertThat(code(call(HttpMethod.PUT,
                "/api/admin/orders/" + orderId + "/status?status=COMPLETED",
                null, adminToken, null))).isEqualTo(200);
    }

    private Map<String, Object> returnShip(String trackingNo) {
        return call(HttpMethod.PUT, "/api/orders/" + orderId + "/return-ship",
                Map.of("trackingNo", trackingNo), buyerToken, null);
    }

    private Map<String, Object> receive(String base, Long refundId, String token) {
        return call(HttpMethod.PUT, base + "/refunds/" + refundId + "/receive",
                Map.of("note", "已收到退货"), token, null);
    }

    @Test
    @DisplayName("退货全流程：申请、同意、填单号、确认收货、退款与回补")
    void return_fullFlow() {
        ship();
        assertThat(code(applyRefund(orderId))).isEqualTo(200);
        assertThat(order().getStatus().name()).isEqualTo("RETURNING");
        assertThat(refund().getType()).isEqualTo("RETURN");
        assertThat(refund().getOriginStatus()).isEqualTo("SHIPPED");

        Long refundId = pendingRefundId(merchantAToken, "/api/merchant");
        assertThat(code(decide("/api/merchant", refundId, "approve", merchantAToken))).isEqualTo(200);
        assertThat(order().getStatus().name()).isEqualTo("RETURNING");
        assertThat(refund().getStatus()).isEqualTo("APPROVED");

        assertThat(code(returnShip("SF10086"))).isEqualTo(200);
        assertThat(order().getStatus().name()).isEqualTo("RETURN_SHIPPED");
        assertThat(refund().getStatus()).isEqualTo("SHIPPED");
        assertThat(refund().getTrackingNo()).isEqualTo("SF10086");

        assertThat(code(receive("/api/merchant", refundId, merchantAToken))).isEqualTo(200);
        assertThat(order().getStatus().name()).isEqualTo("REFUNDED");
        assertThat(refund().getStatus()).isEqualTo("REFUNDED");
        assertThat(stock()).isEqualTo(10);
        assertThat(couponStatus()).isEqualTo("UNUSED");
    }

    @Test
    @DisplayName("退货被拒绝后订单恢复已发货，库存与券不变")
    void return_rejectRestoresShipped() {
        ship();
        assertThat(code(applyRefund(orderId))).isEqualTo(200);
        Long refundId = pendingRefundId(merchantAToken, "/api/merchant");

        assertThat(code(decide("/api/merchant", refundId, "reject", merchantAToken))).isEqualTo(200);
        assertThat(order().getStatus().name()).isEqualTo("SHIPPED");
        assertThat(refund().getStatus()).isEqualTo("REJECTED");
        assertThat(stock()).isEqualTo(8);
        assertThat(couponStatus()).isEqualTo("USED");
    }

    @Test
    @DisplayName("商家未同意退货前不能填写物流单号")
    void return_trackingBeforeApproval_rejected() {
        ship();
        assertThat(code(applyRefund(orderId))).isEqualTo(200);

        assertThat(code(returnShip("SF-EARLY"))).isEqualTo(409);
        assertThat(order().getStatus().name()).isEqualTo("RETURNING");
    }

    @Test
    @DisplayName("其他商家不能确认本店退货")
    void return_otherMerchantCannotReceive() {
        ship();
        assertThat(code(applyRefund(orderId))).isEqualTo(200);
        Long refundId = pendingRefundId(merchantAToken, "/api/merchant");
        assertThat(code(decide("/api/merchant", refundId, "approve", merchantAToken))).isEqualTo(200);
        assertThat(code(returnShip("SF-OTHER"))).isEqualTo(200);

        assertThat(code(receive("/api/merchant", refundId, merchantBToken))).isEqualTo(403);
        assertThat(order().getStatus().name()).isEqualTo("RETURN_SHIPPED");
    }

    @Test
    @DisplayName("已完成订单退货被拒绝后恢复已完成")
    void return_completedOrder_rejectRestoresCompleted() {
        ship();
        complete();
        assertThat(code(applyRefund(orderId))).isEqualTo(200);
        assertThat(refund().getOriginStatus()).isEqualTo("COMPLETED");

        Long refundId = pendingRefundId(adminToken, "/api/admin");
        assertThat(code(decide("/api/admin", refundId, "reject", adminToken))).isEqualTo(200);
        assertThat(order().getStatus().name()).isEqualTo("COMPLETED");
    }
}
