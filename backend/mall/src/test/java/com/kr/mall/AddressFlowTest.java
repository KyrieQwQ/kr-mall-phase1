package com.kr.mall;

import com.kr.mall.repository.AddressRepository;
import com.kr.mall.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 收货地址边界回归：默认地址互斥、数量上限。
 */
class AddressFlowTest extends ApiTestBase {

    @Autowired private AddressRepository addressRepository;
    @Autowired private UserRepository userRepository;

    private String token;

    @BeforeEach
    void setUp() {
        addressRepository.deleteAll();
        userRepository.deleteAll();
        assertThat(code(post("/api/auth/register",
                Map.of("username", "address_user", "password", "Passw0rd!"), null))).isEqualTo(200);
        token = (String) data(post("/api/auth/login",
                Map.of("username", "address_user", "password", "Passw0rd!"), null)).get("token");
    }

    private Map<String, Object> addressBody(int index, boolean isDefault) {
        Map<String, Object> body = new HashMap<>();
        body.put("receiver", "收货人" + index);
        body.put("phone", "13800000000");
        body.put("detail", "测试地址 " + index + " 号");
        body.put("isDefault", isDefault);
        return body;
    }

    private Map<String, Object> addAddress(int index, boolean isDefault) {
        return post("/api/user-actions/addresses", addressBody(index, isDefault), token);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> listAddresses() {
        Map<String, Object> response = get("/api/user-actions/addresses", token);
        assertThat(code(response)).isEqualTo(200);
        return (List<Map<String, Object>>) response.get("data");
    }

    @Test
    @DisplayName("第一个地址即使不勾选也自动成为默认地址")
    void firstAddress_becomesDefault() {
        Map<String, Object> response = addAddress(1, false);
        assertThat(code(response)).isEqualTo(200);
        assertThat(data(response).get("isDefault")).isEqualTo(true);
    }

    @Test
    @DisplayName("新增默认地址会清掉旧默认地址")
    void newDefault_clearsOldDefault() {
        addAddress(1, false);
        assertThat(code(addAddress(2, true))).isEqualTo(200);

        List<Map<String, Object>> addresses = listAddresses();
        assertThat(addresses).hasSize(2);
        assertThat(addresses.get(0).get("isDefault")).isEqualTo(true);
        assertThat(addresses.get(0).get("receiver")).isEqualTo("收货人2");
        assertThat(addresses.get(1).get("isDefault")).isEqualTo(false);
    }

    @Test
    @DisplayName("同一用户最多保存 20 个地址，第 21 个返回 400")
    void addressLimit_is20() {
        for (int i = 1; i <= 20; i++) {
            assertThat(code(addAddress(i, false))).isEqualTo(200);
        }
        assertThat(addressRepository.count()).isEqualTo(20);

        Map<String, Object> overflow = addAddress(21, false);
        assertThat(code(overflow)).isEqualTo(400);
        assertThat(addressRepository.count()).isEqualTo(20);
    }
}
