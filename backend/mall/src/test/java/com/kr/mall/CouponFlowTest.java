package com.kr.mall;

import com.kr.mall.entity.Coupon;
import com.kr.mall.entity.UserCoupon;
import com.kr.mall.repository.CouponRepository;
import com.kr.mall.repository.UserCouponRepository;
import com.kr.mall.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 领券中心状态回归：已领取与已抢光必须由服务端返回，前端不再靠点击试错。
 */
class CouponFlowTest extends ApiTestBase {

    @Autowired private CouponRepository couponRepository;
    @Autowired private UserCouponRepository userCouponRepository;
    @Autowired private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        userCouponRepository.deleteAll();
        couponRepository.deleteAll();
        userRepository.deleteAll();
    }

    private Coupon saveCoupon(int total, int remain) {
        Coupon coupon = new Coupon();
        coupon.setName("新人券");
        coupon.setMinAmount(new BigDecimal("100"));
        coupon.setDiscountAmount(new BigDecimal("20"));
        coupon.setTotalCount(total);
        coupon.setRemainCount(remain);
        return couponRepository.save(coupon);
    }

    private String registerAndLogin(String username) {
        assertThat(code(post("/api/auth/register",
                Map.of("username", username, "password", "Passw0rd!"), null))).isEqualTo(200);
        Map<String, Object> login = post("/api/auth/login",
                Map.of("username", username, "password", "Passw0rd!"), null);
        return (String) data(login).get("token");
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> center(String token) {
        Map<String, Object> response = get("/api/user-actions/coupons/center", token);
        assertThat(code(response)).isEqualTo(200);
        return (List<Map<String, Object>>) response.get("data");
    }

    @Test
    @DisplayName("领券中心返回 claimed / soldOut，并随领取与抢光变化")
    void center_reportsClaimedAndSoldOut() {
        Coupon coupon = saveCoupon(1, 1);
        String alice = registerAndLogin("alice_coupon");
        String bob = registerAndLogin("bob_coupon");

        Map<String, Object> before = center(alice).get(0);
        assertThat(before.get("claimed")).isEqualTo(false);
        assertThat(before.get("soldOut")).isEqualTo(false);

        assertThat(code(post("/api/user-actions/coupons/" + coupon.getId() + "/claim", null, alice)))
                .isEqualTo(200);

        Map<String, Object> afterClaim = center(alice).get(0);
        assertThat(afterClaim.get("claimed")).isEqualTo(true);
        assertThat(afterClaim.get("soldOut")).isEqualTo(true);

        Map<String, Object> bobView = center(bob).get(0);
        assertThat(bobView.get("claimed")).isEqualTo(false);
        assertThat(bobView.get("soldOut")).isEqualTo(true);

        assertThat(code(post("/api/user-actions/coupons/" + coupon.getId() + "/claim", null, bob)))
                .isEqualTo(400);
    }

    @Test
    @DisplayName("重复领取被拒绝，且不重复扣减发行量")
    void claim_twice_rejected() {
        Coupon coupon = saveCoupon(10, 10);
        String alice = registerAndLogin("alice_claim_twice");

        assertThat(code(post("/api/user-actions/coupons/" + coupon.getId() + "/claim", null, alice)))
                .isEqualTo(200);
        assertThat(code(post("/api/user-actions/coupons/" + coupon.getId() + "/claim", null, alice)))
                .isEqualTo(400);

        assertThat(couponRepository.findById(coupon.getId()).orElseThrow().getRemainCount())
                .isEqualTo(9);
        assertThat(userCouponRepository.count()).isEqualTo(1);
    }
}
