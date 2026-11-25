package com.kr.mall.dto;

import java.util.List;

/**
 * 结算结果。
 * <p>
 * 一次结算可能按店铺拆成多笔订单，接口必须返回全部订单，
 * 而不是像旧实现那样只返回第一笔（用户会以为其他店铺的商品没下单）。
 */
public record CheckoutResult(List<OrderView> orders) {}