package com.kr.mall;

import com.kr.mall.entity.Product;
import com.kr.mall.entity.ProductParam;
import com.kr.mall.repository.ProductParamRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 参数对比回归：参数名取并集，缺失的格子给 null。
 */
class CompareTest extends ApiTestBase {

    @Autowired private ProductParamRepository paramRepository;

    private Product cheap;
    private Product premium;

    @BeforeEach
    void setUp() {
        productSkuRepository.deleteAll();
        productRepository.deleteAll();
        paramRepository.deleteAll();

        cheap = saveSingleSkuProduct("入门耳机", "399.00", 10, 1L);
        premium = saveSingleSkuProduct("旗舰耳机", "1299.00", 5, 1L);

        saveParam(cheap.getId(), "单元", "40mm", 0);
        saveParam(premium.getId(), "单元", "50mm", 0);
        saveParam(cheap.getId(), "续航", "28h", 1);
    }

    private void saveParam(Long productId, String name, String value, int sort) {
        ProductParam param = new ProductParam();
        param.setProductId(productId);
        param.setName(name);
        param.setValue(value);
        param.setSort(sort);
        param.setComparable(true);
        paramRepository.save(param);
    }

    @Test
    @DisplayName("参数名取并集，缺参数的商品对应格子为 null")
    @SuppressWarnings("unchecked")
    void compareUnionsParams() {
        Map<String, Object> response = get(
                "/api/products/compare?ids=" + cheap.getId() + "," + premium.getId(), null);
        assertThat(code(response)).isEqualTo(200);
        Map<String, Object> data = data(response);

        List<Map<String, Object>> columns = (List<Map<String, Object>>) data.get("columns");
        assertThat(columns).hasSize(2);

        List<Map<String, Object>> rows = (List<Map<String, Object>>) data.get("rows");
        assertThat(rows).extracting(row -> row.get("name"))
                .containsExactly("单元", "续航");

        Map<String, Object> unit = rows.get(0);
        assertThat((List<Object>) unit.get("values")).containsExactly("40mm", "50mm");

        Map<String, Object> battery = rows.get(1);
        assertThat((List<Object>) battery.get("values")).containsExactly("28h", null);
    }

    @Test
    @DisplayName("最多对比 4 个商品，空参数直接拒绝")
    void compareLimits() {
        assertThat(code(get("/api/products/compare?ids=", null))).isEqualTo(400);
        assertThat(code(get("/api/products/compare?ids=1,2,3,4,5", null))).isEqualTo(400);
    }
}
