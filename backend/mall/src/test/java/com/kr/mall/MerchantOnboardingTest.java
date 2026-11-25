package com.kr.mall;

import com.kr.mall.entity.Shop;
import com.kr.mall.entity.User;
import com.kr.mall.repository.ShopRepository;
import com.kr.mall.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 商家入驻审核回归：新注册商家处于待审核，管理员通过后才能使用商家接口。
 */
class MerchantOnboardingTest extends ApiTestBase {

    @Autowired private UserRepository userRepository;
    @Autowired private ShopRepository shopRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
        shopRepository.deleteAll();
    }

    private Map<String, Object> registerAndLogin(String username) {
        assertThat(code(post("/api/auth/register",
                Map.of("username", username, "password", "Passw0rd!", "role", "MERCHANT"), null)))
                .isEqualTo(200);
        return data(post("/api/auth/login",
                Map.of("username", username, "password", "Passw0rd!"), null));
    }

    private Long shopIdOf(String username) {
        return userRepository.findByUsername(username).orElseThrow().getShopId();
    }

    private String adminToken() {
        User admin = new User();
        admin.setUsername("onboarding_admin");
        admin.setPassword(passwordEncoder.encode("Passw0rd!"));
        admin.setNickname("审核管理员");
        admin.setRole("ADMIN");
        admin.setStatus("ACTIVE");
        userRepository.save(admin);
        return (String) data(post("/api/auth/login",
                Map.of("username", "onboarding_admin", "password", "Passw0rd!"), null)).get("token");
    }

    private void updateShopStatus(String token, Long shopId, String status) {
        assertThat(code(call(HttpMethod.PUT,
                "/api/admin/shops/" + shopId + "/status?status=" + status,
                null, token, null))).isEqualTo(200);
    }

    @Test
    @DisplayName("新注册商家店铺为待审核，登录响应带状态，商家接口被拒绝")
    void merchantRegistration_startsPending() {
        Map<String, Object> login = registerAndLogin("pending_merchant");
        String token = (String) login.get("token");

        assertThat(login.get("shopStatus")).isEqualTo("PENDING");
        Shop shop = shopRepository.findById(shopIdOf("pending_merchant")).orElseThrow();
        assertThat(shop.getStatus()).isEqualTo("PENDING");

        assertThat(code(get("/api/merchant/dashboard", token))).isEqualTo(403);
    }

    @Test
    @DisplayName("管理员审核通过后商家无需重新登录即可使用接口，/auth/me 反映最新状态")
    void adminApproval_enablesMerchant() {
        String token = (String) registerAndLogin("approve_merchant").get("token");
        Long shopId = shopIdOf("approve_merchant");
        String admin = adminToken();

        assertThat(code(get("/api/merchant/dashboard", token))).isEqualTo(403);

        updateShopStatus(admin, shopId, "ACTIVE");

        assertThat(code(get("/api/merchant/dashboard", token))).isEqualTo(200);
        assertThat(data(get("/api/auth/me", token)).get("shopStatus")).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("审核拒绝后商家接口保持拒绝")
    void rejection_blocksMerchant() {
        String token = (String) registerAndLogin("reject_merchant").get("token");
        Long shopId = shopIdOf("reject_merchant");
        String admin = adminToken();

        updateShopStatus(admin, shopId, "REJECTED");

        assertThat(code(get("/api/merchant/dashboard", token))).isEqualTo(403);
        assertThat(shopRepository.findById(shopId).orElseThrow().getStatus()).isEqualTo("REJECTED");
    }
}
