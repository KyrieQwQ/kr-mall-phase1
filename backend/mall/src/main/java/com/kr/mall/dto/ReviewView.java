package com.kr.mall.dto;

import java.time.LocalDateTime;

/**
 * 公开的商品评价视图。
 * <p>
 * 评价是未登录也能读的，因此只暴露展示需要的字段：
 * userId 与 orderId 属于内部标识，不外泄；作者只给昵称，账号注销后回落为「已注销用户」。
 */
public record ReviewView(
        Long id,
        String nickname,
        Integer rating,
        String content,
        LocalDateTime createdAt
) {
}
