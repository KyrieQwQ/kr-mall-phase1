package com.kr.mall;

import com.kr.mall.entity.Address;
import com.kr.mall.entity.Product;
import com.kr.mall.entity.Shop;
import com.kr.mall.entity.User;
import com.kr.mall.repository.AddressRepository;
import com.kr.mall.repository.CartItemRepository;
import com.kr.mall.repository.NotificationRepository;
import com.kr.mall.repository.OrderRepository;
import com.kr.mall.repository.ProductRepository;
import com.kr.mall.repository.RefundRepository;
import com.kr.mall.repository.ShopRepository;
import com.kr.mall.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 站内通知回归：店铺审核与售后结果必须送达相关用户，未读数可清零。
 */
class NotificationFlowTest extends ApiTestBase {

    @Autowired private NotificationRepository notificationRepository;
    @Autowired private RefundRepository refundRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private CartItemRepository cartItemRepository;
    @Autowired private AddressRepository addressRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private ShopRepository shopRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
        refundRepository.deleteAll();
        orderRepository.deleteAll();
        cartItemRepository.deleteAll();
        addressRepository.deleteAll();
        productRepository.deleteAll();
        shopRepository.deleteAll();
        userRepository.deleteAll();
    }

    private Shop saveShop(String name, String status) {
        Shop shop = new Shop();
        shop.setName(name);
        shop.setStatus(status);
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

    private void updateShopStatus(String token, Long shopId, String status) {
        assertThat(code(call(HttpMethod.PUT,
                "/api/admin/shops/" + shopId + "/status?status=" + status,
                null, token, null))).isEqualTo(200);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> notifications(String token) {
        Map<String, Object> response = get("/api/user-actions/notifications?page=0&size=20", token);
        assertThat(code(response)).isEqualTo(200);
        return (List<Map<String, Object>>) data(response).get("content");
    }

    private long unread(String token) {
        Map<String, Object> response = get("/api/user-actions/notifications/unread-count", token);
        assertThat(code(response)).isEqualTo(200);
        return ((Number) response.get("data")).longValue();
    }

    @Test
    @DisplayName("店铺审核通过后商家收到通知，未读数可清零")
    void shopApproval_notifiesMerchant() {
        Shop shop = saveShop("待审核小店", "PENDING");
        saveUser("notify_merchant", "MERCHANT", shop.getId());
        saveUser("notify_admin", "ADMIN", null);
        saveUser("notify_buyer", "USER", null);

        String admin = login("notify_admin");
        updateShopStatus(admin, shop.getId(), "ACTIVE");

        String merchant = login("notify_merchant");
        List<Map<String, Object>> list = notifications(merchant);
        assertThat(list).isNotEmpty();
        assertThat(list.get(0).get("type")).isEqualTo("SHOP_APPROVED");
        assertThat(unread(merchant)).isEqualTo(1);

        assertThat(code(call(HttpMethod.PUT,
                "/api/user-actions/notifications/read-all",
                null, merchant, null))).isEqualTo(200);
        assertThat(unread(merchant)).isZero();

        // 其他用户不能标记别人的通知
        String buyer = login("notify_buyer");
        Long notificationId = ((Number) list.get(0).get("id")).longValue();
        assertThat(code(call(HttpMethod.PUT,
                "/api/user-actions/notifications/" + notificationId + "/read",
                null, buyer, null))).isEqualTo(404);
    }

    @Test
    @DisplayName("售后申请通知商家，审核结果通知买家")
    void refundFlow_notifiesBothSides() {
        Shop shop = saveShop("通知店", "ACTIVE");
        saveUser("refund_notify_merchant", "MERCHANT", shop.getId());
        User buyer = saveUser("refund_notify_buyer", "USER", null);
        saveUser("refund_notify_admin", "ADMIN", null);

        Product product = new Product();
        product.setName("通知商品");
        product.setPrice(new BigDecimal("30.00"));
        product.setStock(5);
        product.setShopId(shop.getId());
        product.setActive(true);
        product = productRepository.save(product);

        Address address = new Address();
        address.setUserId(buyer.getId());
        address.setReceiver("张三");
        address.setPhone("13800000000");
        address.setDetail("通知测试地址");
        address.setIsDefault(true);
        address = addressRepository.save(address);

        String buyerToken = login("refund_notify_buyer");
        String merchantToken = login("refund_notify_merchant");

        assertThat(code(post("/api/cart",
                Map.of("productId", product.getId(), "quantity", 1), buyerToken))).isEqualTo(200);
        Map<String, Object> checkout = call(HttpMethod.POST, "/api/orders/checkout",
                Map.of("addressId", address.getId()), buyerToken, UUID.randomUUID().toString());
        assertThat(code(checkout)).isEqualTo(200);
        long orderId = ((Number) ((Map<?, ?>) ((List<?>) data(checkout).get("orders")).get(0)).get("id"))
                .longValue();
        assertThat(code(post("/api/orders/pay/" + orderId, null, buyerToken))).isEqualTo(200);

        assertThat(code(post("/api/orders/" + orderId + "/refund",
                Map.of("reason", "不想要了"), buyerToken))).isEqualTo(200);

        List<Map<String, Object>> merchantNotices = notifications(merchantToken);
        assertThat(merchantNotices.stream().map(n -> n.get("type")))
                .contains("REFUND_REQUESTED");

        Long refundId = refundRepository.findAll().get(0).getId();
        assertThat(code(call(HttpMethod.PUT,
                "/api/merchant/refunds/" + refundId + "/approve",
                Map.of("note", "同意"), merchantToken, null))).isEqualTo(200);

        List<Map<String, Object>> buyerNotices = notifications(buyerToken);
        assertThat(buyerNotices.stream().map(n -> n.get("type")))
                .contains("REFUND_COMPLETED");
    }
}
