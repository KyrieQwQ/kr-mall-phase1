package com.kr.mall.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * 目录类聚合查询：规格筛选与 facet 计数。
 * <p>
 * 这两类查询要跨 SKU 关联表统计，用 JPQL 写出来既不直观也难优化，
 * 因此直接用 JdbcTemplate 写原生 SQL——参数全部走占位符，不做字符串拼接。
 */
@Repository
public class CatalogQueryRepository {

    private final JdbcTemplate jdbc;

    public CatalogQueryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * 找出同时满足所有规格组的商品。
     * <p>
     * 同组多个值命中同一个 SKU 集合，用 COUNT(DISTINCT group_id) 与组数比较，
     * 保证「颜色=黑 AND 容量=128GB」而不是「颜色=黑 OR 容量=128GB」。
     */
    public List<Long> findProductIdsMatchingSpecs(Collection<Long> valueIds, int groupCount) {
        if (valueIds == null || valueIds.isEmpty() || groupCount <= 0) {
            return Collections.emptyList();
        }
        String placeholders = String.join(",", Collections.nCopies(valueIds.size(), "?"));
        // 关联表只有 sku_id 与 spec_value_id，商品维度要从 product_sku 上取
        String sql = "SELECT s.product_id FROM product_sku_spec_value ssv "
                + "JOIN product_sku s ON s.id = ssv.sku_id AND s.active = TRUE "
                + "JOIN product_spec_value pv ON pv.id = ssv.spec_value_id "
                + "WHERE ssv.spec_value_id IN (" + placeholders + ") "
                + "GROUP BY s.product_id HAVING COUNT(DISTINCT pv.group_id) >= ?";
        List<Object> args = new ArrayList<>(valueIds);
        args.add(groupCount);
        return jdbc.queryForList(sql, Long.class, args.toArray());
    }

    /**
     * 把「规格组名 + 规格值」解析成规格值 ID 集合。
     * <p>
     * 规格值是商品级的，所以同一个「颜色=黑」会命中多个商品各自的那一行；
     * 后续按商品聚合时天然按商品区分，不需要额外的商品过滤。
     */
    public List<Long> findSpecValueIds(String groupName, Collection<String> values) {
        if (groupName == null || groupName.isBlank() || values == null || values.isEmpty()) {
            return Collections.emptyList();
        }
        String placeholders = String.join(",", Collections.nCopies(values.size(), "?"));
        String sql = "SELECT pv.id FROM product_spec_value pv "
                + "JOIN product_spec_group g ON g.id = pv.group_id "
                + "WHERE g.name = ? AND pv.spec_value IN (" + placeholders + ")";
        List<Object> args = new ArrayList<>();
        args.add(groupName);
        args.addAll(values);
        return jdbc.queryForList(sql, Long.class, args.toArray());
    }

    /**
     * 统计给定商品集合里，每个规格值覆盖了多少个商品。
     * <p>
     * 返回 [product_id, spec_value_id] 两列，调用方在内存里去重计数，
     * 避免为每个规格值单独发一条 COUNT。
     */
    public List<Object[]> findSpecValueCoverage(Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyList();
        }
        String placeholders = String.join(",", Collections.nCopies(productIds.size(), "?"));
        String sql = "SELECT DISTINCT s.product_id, ssv.spec_value_id "
                + "FROM product_sku s JOIN product_sku_spec_value ssv ON ssv.sku_id = s.id "
                + "WHERE s.active = TRUE AND s.product_id IN (" + placeholders + ")";
        return jdbc.query(sql, (rs, i) -> new Object[]{rs.getLong(1), rs.getLong(2)},
                productIds.toArray());
    }
}
