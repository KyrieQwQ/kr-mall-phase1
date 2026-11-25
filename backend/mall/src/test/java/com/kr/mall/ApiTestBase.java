package com.kr.mall;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/**
 * 接口级测试基座：通过真实 HTTP 端口调用，覆盖拦截器、JWT、序列化与事务边界。
 * <p>
 * 使用 H2 内存库 + 进程内幂等存储（见 application-test.yml），不依赖 MySQL / Redis。
 * 注意：测试方法**不能**加 @Transactional——HTTP 请求在另一个线程/事务里，
 * 未提交的数据对服务端不可见。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
abstract class ApiTestBase {

    @Autowired
    protected TestRestTemplate rest;

    /** 发送请求；token / requestId 为 null 时不带对应头 */
    protected Map<String, Object> call(HttpMethod method, String path, Object body,
                                       String token, String requestId) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.setBearerAuth(token);
        }
        if (requestId != null) {
            headers.set("X-Request-Id", requestId);
        }
        ResponseEntity<Map<String, Object>> response = rest.exchange(
                path, method, new HttpEntity<>(body, headers),
                new ParameterizedTypeReference<Map<String, Object>>() {
                });
        return response.getBody();
    }

    protected Map<String, Object> post(String path, Object body, String token) {
        return call(HttpMethod.POST, path, body, token, null);
    }

    protected Map<String, Object> get(String path, String token) {
        return call(HttpMethod.GET, path, null, token, null);
    }

    /** 业务状态码；响应体为空时返回 -1 */
    protected int code(Map<String, Object> response) {
        return response == null ? -1 : ((Number) response.get("code")).intValue();
    }

    /** 取 Result.data，断言失败时给出更清晰的错误 */
    @SuppressWarnings("unchecked")
    protected Map<String, Object> data(Map<String, Object> response) {
        Object data = response == null ? null : response.get("data");
        if (!(data instanceof Map)) {
            throw new AssertionError("响应中没有 data 对象：" + response);
        }
        return (Map<String, Object>) data;
    }

    /** JSON 数字统一转成两位小数金额，避免 Double/Integer 比较歧义 */
    protected BigDecimal money(Object raw) {
        return new BigDecimal(String.valueOf(raw)).setScale(2, RoundingMode.HALF_UP);
    }

    protected long id(Map<String, Object> data) {
        return ((Number) data.get("id")).longValue();
    }
}
