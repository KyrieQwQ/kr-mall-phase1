package com.kr.mall.dto;

import com.kr.mall.entity.User;

import java.time.LocalDateTime;

/**
 * 后台用户视图。
 * <p>
 * 即使 User.password 已经标了 WRITE_ONLY，后台接口也不应该把实体直接暴露出去：
 * 实体新增字段（比如以后加的手机号、身份证）会自动出现在响应里。显式 DTO 更安全。
 */
public record UserView(
        Long id,
        String username,
        String nickname,
        String avatar,
        String role,
        Long shopId,
        String status,
        LocalDateTime createdAt
) {

    public static UserView from(User u) {
        return new UserView(u.getId(), u.getUsername(), u.getNickname(), u.getAvatar(),
                u.getRole(), u.getShopId(), u.getStatus(), u.getCreatedAt());
    }
}
