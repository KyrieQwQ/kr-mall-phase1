package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.common.Constants;
import com.kr.mall.common.PageResult;
import com.kr.mall.common.Paging;
import com.kr.mall.dto.NotificationView;
import com.kr.mall.entity.Notification;
import com.kr.mall.repository.NotificationRepository;
import com.kr.mall.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 站内通知：写入审核结果、售后进展，并提供用户自己的消息列表。
 * <p>
 * 通知与业务在同一事务内写入：业务成功但通知丢失比通知失败更糟，
 * 因此不吞异常；通知内容只使用内部生成的短文本，不拼接用户输入的长内容。
 */
@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationService(NotificationRepository notificationRepository,
                               UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    /** 发给单个用户 */
    @Transactional
    public void notifyUser(Long userId, String type, String title, String content, String link) {
        if (userId == null) {
            return;
        }
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setType(type);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setLink(link);
        notificationRepository.save(notification);
    }

    /** 发给店铺对应的商家；没有商家账号（平台自营）时发给所有管理员 */
    @Transactional
    public void notifyMerchant(Long shopId, String type, String title, String content, String link) {
        if (shopId != null && shopId > 0) {
            var merchant = userRepository.findFirstByShopIdAndRole(shopId, Constants.ROLE_MERCHANT);
            if (merchant.isPresent()) {
                notifyUser(merchant.get().getId(), type, title, content, link);
                return;
            }
        }
        notifyAdmins(type, title, content, link);
    }

    /** 发给所有平台管理员 */
    @Transactional
    public void notifyAdmins(String type, String title, String content, String link) {
        for (var admin : userRepository.findByRole(Constants.ROLE_ADMIN)) {
            notifyUser(admin.getId(), type, title, content, link);
        }
    }

    @Transactional(readOnly = true)
    public PageResult<NotificationView> page(Long userId, int page, int size) {
        Page<Notification> result = notificationRepository
                .findByUserIdOrderByCreatedAtDesc(userId, Paging.of(page, size));
        return PageResult.of(result, NotificationView::from);
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return notificationRepository.countByUserIdAndReadFlagFalse(userId);
    }

    @Transactional
    public void markRead(Long userId, Long notificationId) {
        if (notificationRepository.markRead(notificationId, userId) == 0) {
            throw new BusinessException(404, "通知不存在");
        }
    }

    @Transactional
    public void markAllRead(Long userId) {
        notificationRepository.markAllRead(userId);
    }
}
