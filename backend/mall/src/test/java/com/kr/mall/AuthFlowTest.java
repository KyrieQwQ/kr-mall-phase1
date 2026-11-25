package com.kr.mall;

import com.kr.mall.entity.User;
import com.kr.mall.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 认证链路回归：口令必须哈希存储、登录可用、受保护接口必须带 token。
 */
class AuthFlowTest extends ApiTestBase {

    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @BeforeEach
    void cleanUsers() {
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("注册的口令以 BCrypt 哈希入库，且能用原口令登录")
    void register_storesBcryptHash() {
        assertThat(code(post("/api/auth/register",
                Map.of("username", "alice", "password", "Passw0rd!"), null))).isEqualTo(200);

        User saved = userRepository.findByUsername("alice").orElseThrow();
        assertThat(saved.getPassword()).startsWith("$2a$");
        assertThat(saved.getPassword()).doesNotContain("Passw0rd!");
        assertThat(passwordEncoder.matches("Passw0rd!", saved.getPassword())).isTrue();

        Map<String, Object> login = post("/api/auth/login",
                Map.of("username", "alice", "password", "Passw0rd!"), null);
        assertThat(code(login)).isEqualTo(200);
        assertThat((String) data(login).get("token")).isNotBlank();
    }

    @Test
    @DisplayName("错误口令不能登录，且返回统一错误码")
    void login_wrongPassword_rejected() {
        post("/api/auth/register", Map.of("username", "bob", "password", "Passw0rd!"), null);

        Map<String, Object> login = post("/api/auth/login",
                Map.of("username", "bob", "password", "wrong-password"), null);
        assertThat(code(login)).isEqualTo(400);
        assertThat(login.get("data")).isNull();
    }

    @Test
    @DisplayName("无 token 访问购物车返回 401，带 token 返回 200")
    void cart_requiresValidToken() {
        Map<String, Object> anonymous = get("/api/cart", null);
        assertThat(anonymous.get("code")).isEqualTo(401);

        post("/api/auth/register", Map.of("username", "carol", "password", "Passw0rd!"), null);
        String token = (String) data(post("/api/auth/login",
                Map.of("username", "carol", "password", "Passw0rd!"), null)).get("token");

        assertThat(code(get("/api/cart", token))).isEqualTo(200);
    }

    @Test
    @DisplayName("注册口令至少 8 位且同时包含字母和数字")
    void register_rejectsWeakPassword() {
        assertThat(code(post("/api/auth/register",
                Map.of("username", "weak_short", "password", "abc1234"), null))).isEqualTo(400);
        assertThat(code(post("/api/auth/register",
                Map.of("username", "weak_digits", "password", "12345678"), null))).isEqualTo(400);
        assertThat(code(post("/api/auth/register",
                Map.of("username", "weak_letters", "password", "abcdefgh"), null))).isEqualTo(400);
        assertThat(code(post("/api/auth/register",
                Map.of("username", "strong_user", "password", "Passw0rd!"), null))).isEqualTo(200);
    }

    @Test
    @DisplayName("同一用户名连续失败 5 次后返回 429，其他用户名不受影响")
    void login_isThrottled_perUsername() {
        post("/api/auth/register",
                Map.of("username", "throttle_user", "password", "Passw0rd!"), null);
        for (int i = 0; i < 5; i++) {
            assertThat(code(post("/api/auth/login",
                    Map.of("username", "throttle_user", "password", "wrong-pass"), null)))
                    .isEqualTo(400);
        }
        // 第 6 次即使口令正确也被限流挡住
        assertThat(code(post("/api/auth/login",
                Map.of("username", "throttle_user", "password", "Passw0rd!"), null)))
                .isEqualTo(429);

        post("/api/auth/register",
                Map.of("username", "throttle_other", "password", "Passw0rd!"), null);
        assertThat(code(post("/api/auth/login",
                Map.of("username", "throttle_other", "password", "Passw0rd!"), null)))
                .isEqualTo(200);
    }

    @Test
    @DisplayName("登出后旧 token 立即失效，重新登录可用")
    void logout_invalidatesOldToken() {
        post("/api/auth/register",
                Map.of("username", "logout_user", "password", "Passw0rd!"), null);
        String oldToken = (String) data(post("/api/auth/login",
                Map.of("username", "logout_user", "password", "Passw0rd!"), null)).get("token");

        assertThat(code(get("/api/cart", oldToken))).isEqualTo(200);
        assertThat(code(post("/api/auth/logout", null, oldToken))).isEqualTo(200);

        // 服务端吊销：旧 token 的版本号已经落后
        assertThat(code(get("/api/cart", oldToken))).isEqualTo(401);

        String newToken = (String) data(post("/api/auth/login",
                Map.of("username", "logout_user", "password", "Passw0rd!"), null)).get("token");
        assertThat(code(get("/api/cart", newToken))).isEqualTo(200);
    }

    @Test
    @DisplayName("成功登录后失败计数清零，不会累计触发限流")
    void login_successResetsFailureCount() {
        post("/api/auth/register",
                Map.of("username", "reset_user", "password", "Passw0rd!"), null);

        for (int i = 0; i < 4; i++) {
            assertThat(code(post("/api/auth/login",
                    Map.of("username", "reset_user", "password", "wrong-pass"), null)))
                    .isEqualTo(400);
        }
        assertThat(code(post("/api/auth/login",
                Map.of("username", "reset_user", "password", "Passw0rd!"), null))).isEqualTo(200);

        // 若成功登录没有清零，下面第一次失败就会累计到第 6 次并返回 429
        for (int i = 0; i < 4; i++) {
            assertThat(code(post("/api/auth/login",
                    Map.of("username", "reset_user", "password", "wrong-pass"), null)))
                    .isEqualTo(400);
        }
        assertThat(code(post("/api/auth/login",
                Map.of("username", "reset_user", "password", "Passw0rd!"), null))).isEqualTo(200);
    }
}
