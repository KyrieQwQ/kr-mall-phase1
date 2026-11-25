package com.kr.mall.dto;

import java.math.BigDecimal;

/** 商家仪表盘：订单数与累计销售额由数据库聚合，不再把全店订单拉到内存里求和。 */
public record MerchantDashboardView(long orderCount, BigDecimal revenue) {
}
