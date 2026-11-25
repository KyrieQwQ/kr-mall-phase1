package com.kr.mall.dto;

import com.kr.mall.entity.Notification;

import java.time.LocalDateTime;

/** 站内通知视图。 */
public record NotificationView(
        Long id,
        String type,
        String title,
        String content,
        String link,
        boolean read,
        LocalDateTime createdAt
) {

    public static NotificationView from(Notification notification) {
        return new NotificationView(
                notification.getId(),
                notification.getType(),
                notification.getTitle(),
                notification.getContent(),
                notification.getLink(),
                Boolean.TRUE.equals(notification.getReadFlag()),
                notification.getCreatedAt());
    }
}
