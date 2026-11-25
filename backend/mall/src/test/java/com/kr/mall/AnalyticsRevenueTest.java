package com.kr.mall;

import com.kr.mall.entity.Address;
import com.kr.mall.entity.Coupon;
import com.kr.mall.entity.Product;
import com.kr.mall.entity.Shop;
import com.kr.mall.entity.User;
import com.kr.mall.entity.UserCoupon;
import com.kr.mall.repository.AddressRepository;
import com.kr.mall.repository.CartItemRepository;
import com.kr.mall.repository.CouponRepository;
import com.kr.mall.repository.OrderRepository;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 经营分析口径回归：销售额是订单的实付金额（total_amount 已经扣过优惠），不能再减一次券。
 */
class AnalyticsRevenueTest extends ApiTestBase {

    @Autowired private UserRepository userRepository;
    @Autowired private AddressRepository addressRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private CartItemRepository cartItemRepository;
    @Autowired private ShopRepository shopRepository;
    @Autowired private CouponRepository couponRepository;
    @Autowired private UserCouponRepository userCouponRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private String merchantToken;
    private String buyerToken;
    private Address address;
    private Long userCouponId;
    private Product product;

    @BeforeEach
    void setUp() {
        cartItemRepository.deleteAll();
        orderRepository.deleteAll();
        addressRepository.deleteAll();
        userCouponRepository.deleteAll();
        couponRepository.deleteAll();
        productSkuRepository.deleteAll();
        productRepository.deleteAll();
        shopRepository.deleteAll();
        userRepository.deleteAll();

        Shop shop = new Shop();
        shop.setName("自营店");
        shop.setStatus("ACTIVE");
        shop = shopRepository.save(shop);

        saveUser("analytics_merchant", "MERCHANT", shop.getId());
        User buyer = saveUser("analytics_buyer", "USER", null);

        address = new Address();
        address.setUserId(buyer.getId());
        address.setReceiver("张三");
        address.setPhone("13800000000");
        address.setDetail("测试地址");
        address.setIsDefault(true);
        address = addressRepository.save(address);

        // 商品挂在这家店下面，订单才会出现在该店的经营分析里
        product = saveSingleSkuProduct("分析用商品", "60.00", 20, shop.getId());

        Coupon coupon = new Coupon();
        coupon.setName("满 100 减 20");
        coupon.setMinAmount(new BigDecimal("100"));
        coupon.setDiscountAmount(new BigDecimal("20"));
        coupon.setTotalCount(10);
        coupon.setRemainCount(10);
        coupon = couponRepository.save(coupon);

        UserCoupon uc = new UserCoupon();
        uc.setUserId(buyer.getId());
        uc.setCouponId(coupon.getId());
        userCouponId = userCouponRepository.save(uc).getId();

        merchantToken = login("analytics_merchant");
        buyerToken = login("analytics_buyer");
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

    @Test
    @DisplayName("销售额等于订单实付，不会把优惠重复扣一次")
    @SuppressWarnings("unchecked")
    void revenueIsNetAmount() {
        // 60 × 2 = 120，用满 100 减 20 的券，实付 100
        assertThat(code(post("/api/cart",
                Map.of("skuId", singleSkuId(product.getId()), "quantity", 2), buyerToken)))
                .isEqualTo(200);

        Map<String, Object> checkout = call(HttpMethod.POST, "/api/orders/checkout",
                Map.of("addressId", address.getId(), "userCouponId", userCouponId),
                buyerToken, UUID.randomUUID().toString());
        assertThat(code(checkout)).isEqualTo(200);
        Map<String, Object> order =
                (Map<String, Object>) ((List<?>) data(checkout).get("orders")).get(0);
        BigDecimal paid = money(order.get("totalAmount"));
        assertThat(paid).isEqualByComparingTo(new BigDecimal("100.00"));

        assertThat(code(post("/api/orders/pay/" + id(order), null, buyerToken))).isEqualTo(200);

        Map<String, Object> analytics = data(get("/api/merchant/analytics?days=7", merchantToken));
        Map<String, Object> summary = (Map<String, Object>) analytics.get("summary");
        assertThat(summary).isNotNull();
        // 只扣一次券：100，而不是 100 - 20 = 80
        assertThat(money(summary.get("revenue"))).isEqualByComparingTo(new BigDecimal("100.00"));
    }
}
