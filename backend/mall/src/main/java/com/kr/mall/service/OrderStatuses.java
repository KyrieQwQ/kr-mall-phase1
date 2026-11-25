package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.entity.OrderStatus;

/**
 * 订单状态字符串解析与状态迁移结果校验。
 * <p>
 * 放在 service 层而不是 {@link OrderStatus} 枚举里，避免实体层反向依赖业务异常。
 * 错误码与文案与各调用方保持一致：
 * <ul>
 *     <li>非法状态字符串 -> 400「非法订单状态：xxx」；</li>
 *     <li>条件 UPDATE 未命中 -> 409「订单状态已变化，请刷新后重试」。</li>
 * </ul>
 */
final class OrderStatuses {

    private OrderStatuses() {
    }

    /** 把前端传入的状态字符串转换为枚举；非法值转成 400 而不是 500 */
    static OrderStatus parse(String status) {
        try {
            return OrderStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(400, "非法订单状态：" + status);
        }
    }

    /**
     * 条件 UPDATE 必须影响一行才算迁移成功；0 行说明状态已被并发请求改掉。
     * 只负责抛错，条件 UPDATE 本身留在各 Service/Repository。
     */
    static void ensureTransitioned(int rows) {
        if (rows == 0) {
            throw new BusinessException(409, "订单状态已变化，请刷新后重试");
        }
    }

    /**
     * 迁移前置检查：当前状态不允许到达目标状态时给出统一文案。
     *
     * @param actionLabel 动作词，例如「支付」「发货」「取消」「变更为「已发货」」
     */
    static void requireTransition(OrderStatus current, OrderStatus target, String actionLabel) {
        if (current == null || !current.canTransitionTo(target)) {
            throw new BusinessException(409,
                    "订单当前状态为「" + labelOf(current) + "」，不能" + actionLabel);
        }
    }

    /** 展示用状态文案；null 视为「未知」（兼容历史数据） */
    static String labelOf(OrderStatus status) {
        return status == null ? "未知" : status.getLabel();
    }
}
