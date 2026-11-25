package com.kr.mall.dto;

/**
 * 登录成功响应。
 * <p>
 * shopId 对普通买家固定为 0，保持前端既有约定（0 表示没有店铺）。
 */
public record LoginResponse(
        String token,
        Long userId,
        String nickname,
        String role,
        Long shopId,
        String shopStatus
) {
}
