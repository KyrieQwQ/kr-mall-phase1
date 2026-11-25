package com.kr.mall;

import com.kr.mall.entity.Product;
import com.kr.mall.entity.ProductSku;
import com.kr.mall.entity.ProductSpecGroup;
import com.kr.mall.entity.ProductSpecValue;
import com.kr.mall.repository.ProductRepository;
import com.kr.mall.repository.ProductSkuRepository;
import com.kr.mall.repository.ProductSpecGroupRepository;
import com.kr.mall.repository.ProductSpecValueRepository;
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
import java.util.LinkedHashSet;
import java.util.List;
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

    // ------------------------------------------------------------------
    // 多规格改造后的测试数据准备：价格与库存都在 SKU 上，
    // 只需要单规格商品的用例统一走这两个辅助方法，避免每个测试各写一遍规格与 SKU。
    // ------------------------------------------------------------------

    @Autowired
    protected ProductRepository productRepository;

    @Autowired
    protected ProductSkuRepository productSkuRepository;

    @Autowired
    protected ProductSpecGroupRepository productSpecGroupRepository;

    @Autowired
    protected ProductSpecValueRepository productSpecValueRepository;

    /** 建一个单规格商品：规格组「规格」只有一个值「标准」，价格与库存落在唯一的 SKU 上 */
    protected Product saveSingleSkuProduct(String name, String price, int stock, Long shopId) {
        BigDecimal amount = new BigDecimal(price);
        Product product = new Product();
        product.setName(name);
        product.setShopId(shopId);
        product.setActive(true);
        product.setMinPrice(amount);
        product.setMaxPrice(amount);
        product.setTotalStock(stock);
        product = productRepository.save(product);

        ProductSpecGroup group = new ProductSpecGroup();
        group.setProductId(product.getId());
        group.setName("规格");
        group.setSort(0);
        group = productSpecGroupRepository.save(group);

        ProductSpecValue value = new ProductSpecValue();
        value.setGroupId(group.getId());
        value.setProductId(product.getId());
        value.setValue("标准");
        value.setSort(0);
        value = productSpecValueRepository.save(value);

        ProductSku sku = new ProductSku();
        sku.setProductId(product.getId());
        sku.setSpecKey(String.valueOf(value.getId()));
        sku.setSpecText("标准");
        sku.setPrice(amount);
        sku.setStock(stock);
        sku.setActive(true);
        sku.setSpecValueIds(new LinkedHashSet<>(List.of(value.getId())));
        productSkuRepository.save(sku);
        return product;
    }

    /** 单规格商品唯一的 SKU ID */
    protected Long singleSkuId(Long productId) {
        return productSkuRepository.findByProductIdOrderByIdAsc(productId).stream()
                .findFirst()
                .orElseThrow(() -> new AssertionError("商品没有 SKU：" + productId))
                .getId();
    }

    /** 单规格商品唯一 SKU 的当前库存 */
    protected int singleSkuStock(Long productId) {
        return productSkuRepository.findById(singleSkuId(productId)).orElseThrow().getStock();
    }
}
