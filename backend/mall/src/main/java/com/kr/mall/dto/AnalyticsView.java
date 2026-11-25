package com.kr.mall.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商家经营看板数据：趋势、分类占比、状态占比、热销排行，全部由数据库聚合。
 * 统计口径：只计已支付及之后的订单，金额为实付（订单金额 - 优惠）。
 */
public record AnalyticsView(
        int days,
        String generatedAt,
        Summary summary,
        List<TrendPoint> trend,
        List<CategoryShare> categories,
        List<StatusShare> statusShare,
        List<TopProduct> topProducts) {

    /** 汇总指标 */
    public record Summary(long orderCount, BigDecimal revenue, BigDecimal avgOrderAmount, long refundCount) {
    }

    /** 按天趋势 */
    public record TrendPoint(String date, long orderCount, BigDecimal revenue) {
    }

    /** 分类销售占比 */
    public record CategoryShare(String name, BigDecimal revenue) {
    }

    /** 订单状态占比 */
    public record StatusShare(String status, long count) {
    }

    /** 商品销售排行 */
    public record TopProduct(String name, long quantity, BigDecimal revenue) {
    }
}
