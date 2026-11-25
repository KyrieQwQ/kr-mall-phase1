package com.kr.mall.dto;

/**
 * 当前登录用户的身份信息（不含 token）。
 * 商家后台用它刷新店铺审核状态，避免审核通过后必须重新登录。
 */
public record ProfileResponse(
        Long userId,
        String nickname,
        String role,
        Long shopId,
        String shopStatus
) {
}
