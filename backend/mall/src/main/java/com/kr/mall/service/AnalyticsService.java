package com.kr.mall.service;

import com.kr.mall.dto.AnalyticsView;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 商家经营看板统计。
 * <p>
 * 全部使用聚合 SQL，数据只来自当前店铺的订单与售后；统计口径与商家仪表盘一致：
 * 只计 PAID / SHIPPED / COMPLETED，金额按实付（订单金额 - 优惠）计算。
 * shopId 由 Controller 从拦截器注入，不接受前端传参。
 */
@Service
public class AnalyticsService {

    /** 计入营收的订单状态，与 MerchantService 保持一致 */
    private static final String REVENUE_IN = "('PAID','SHIPPED','COMPLETED')";
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final JdbcTemplate jdbc;

    public AnalyticsService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public AnalyticsView analyze(Long shopId, int days) {
        int span = Math.min(Math.max(days, 1), 365);
        LocalDateTime from = LocalDate.now().minusDays(span - 1L).atStartOfDay();

        AnalyticsView.Summary summary = jdbc.queryForObject(
                "SELECT COUNT(*), COALESCE(SUM(total_amount - COALESCE(discount_amount, 0)), 0) " +
                        "FROM orders WHERE shop_id = ? AND status IN " + REVENUE_IN + " AND created_at >= ?",
                (rs, i) -> {
                    long count = rs.getLong(1);
                    BigDecimal revenue = rs.getBigDecimal(2);
                    BigDecimal avg = count == 0 ? BigDecimal.ZERO
                            : revenue.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
                    return new AnalyticsView.Summary(count, revenue, avg, 0);
                }, shopId, from);

        long refundCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM refunds WHERE shop_id = ? AND created_at >= ?",
                Long.class, shopId, from);

        summary = new AnalyticsView.Summary(summary.orderCount(), summary.revenue(),
                summary.avgOrderAmount(), refundCount);

        List<AnalyticsView.TrendPoint> rawTrend = jdbc.query(
                "SELECT CAST(created_at AS DATE) AS d, COUNT(*), " +
                        "COALESCE(SUM(total_amount - COALESCE(discount_amount, 0)), 0) " +
                        "FROM orders WHERE shop_id = ? AND status IN " + REVENUE_IN + " AND created_at >= ? " +
                        "GROUP BY CAST(created_at AS DATE) ORDER BY d",
                (rs, i) -> new AnalyticsView.TrendPoint(
                        rs.getDate(1).toLocalDate().toString(), rs.getLong(2), rs.getBigDecimal(3)),
                shopId, from);

        // 补齐没有订单的日期，保证折线连续
        Map<String, AnalyticsView.TrendPoint> byDate = new java.util.HashMap<>();
        for (AnalyticsView.TrendPoint p : rawTrend) {
            byDate.put(p.date(), p);
        }
        List<AnalyticsView.TrendPoint> trend = new java.util.ArrayList<>();
        for (LocalDate d = from.toLocalDate(); !d.isAfter(LocalDate.now()); d = d.plusDays(1)) {
            String key = d.toString();
            trend.add(byDate.getOrDefault(key,
                    new AnalyticsView.TrendPoint(key, 0, BigDecimal.ZERO)));
        }

        List<AnalyticsView.CategoryShare> categories = jdbc.query(
                "SELECT COALESCE(c.name, '未分类') AS nm, " +
                        "COALESCE(SUM(oi.quantity * oi.price), 0) AS amt " +
                        "FROM order_items oi JOIN orders o ON oi.order_id = o.id " +
                        "LEFT JOIN products p ON oi.product_id = p.id " +
                        "LEFT JOIN categories c ON p.category_id = c.id " +
                        "WHERE o.shop_id = ? AND o.status IN " + REVENUE_IN + " AND o.created_at >= ? " +
                        "GROUP BY COALESCE(c.name, '未分类') ORDER BY amt DESC",
                (rs, i) -> new AnalyticsView.CategoryShare(rs.getString(1), rs.getBigDecimal(2)),
                shopId, from);

        List<AnalyticsView.StatusShare> statusShare = jdbc.query(
                "SELECT status, COUNT(*) FROM orders WHERE shop_id = ? AND created_at >= ? " +
                        "GROUP BY status ORDER BY status",
                (rs, i) -> new AnalyticsView.StatusShare(rs.getString(1), rs.getLong(2)),
                shopId, from);

        List<AnalyticsView.TopProduct> topProducts = jdbc.query(
                "SELECT oi.product_name, SUM(oi.quantity), SUM(oi.quantity * oi.price) " +
                        "FROM order_items oi JOIN orders o ON oi.order_id = o.id " +
                        "WHERE o.shop_id = ? AND o.status IN " + REVENUE_IN + " AND o.created_at >= ? " +
                        "GROUP BY oi.product_name ORDER BY 3 DESC LIMIT 5",
                (rs, i) -> new AnalyticsView.TopProduct(
                        rs.getString(1), rs.getLong(2), rs.getBigDecimal(3)),
                shopId, from);

        return new AnalyticsView(span, LocalDateTime.now().format(TS), summary,
                trend, categories, statusShare, topProducts);
    }
}
