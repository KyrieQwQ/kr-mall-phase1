package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.common.Constants;
import com.kr.mall.dto.CouponCenterView;
import com.kr.mall.dto.UserCouponView;
import com.kr.mall.entity.Coupon;
import com.kr.mall.entity.UserCoupon;
import com.kr.mall.repository.CouponRepository;
import com.kr.mall.repository.UserCouponRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 优惠券服务：领券中心、领取、我的优惠券。
 * <p>
 * 领券的两个并发风险都在这里解决：
 * <ul>
 *     <li>超发：{@code update ... set remain_count = remain_count - 1 where remain_count > 0}；</li>
 *     <li>重复领取：先查一次给友好提示，再由 (user_id, coupon_id) 唯一索引兜底并发窗口。</li>
 * </ul>
 */
@Service
public class CouponService {

    private final CouponRepository couponRepository;
    private final UserCouponRepository userCouponRepository;

    public CouponService(CouponRepository couponRepository,
                         UserCouponRepository userCouponRepository) {
        this.couponRepository = couponRepository;
        this.userCouponRepository = userCouponRepository;
    }

    /** 领券中心：券模板 + 当前用户是否已领 + 是否抢光（两次查询，不做 N+1） */
    @Transactional(readOnly = true)
    public List<CouponCenterView> center(Long userId) {
        Set<Long> claimedIds = new HashSet<>(userCouponRepository.findCouponIdsByUserId(userId));
        return couponRepository.findAllByOrderByIdAsc().stream()
                .map(coupon -> CouponCenterView.from(coupon, claimedIds.contains(coupon.getId())))
                .toList();
    }

    /** 领取优惠券 */
    @Transactional
    public void claim(Long userId, Long couponId) {
        couponRepository.findById(couponId)
                .orElseThrow(() -> new BusinessException(404, "优惠券不存在"));

        if (userCouponRepository.existsByUserIdAndCouponId(userId, couponId)) {
            throw new BusinessException(400, "您已领取过");
        }

        // 原子扣减发行量：并发下不会超发
        int rows = couponRepository.claimOne(couponId);
        if (rows == 0) {
            throw new BusinessException(400, "已抢光");
        }

        UserCoupon userCoupon = new UserCoupon();
        userCoupon.setUserId(userId);
        userCoupon.setCouponId(couponId);
        userCoupon.setStatus(Constants.COUPON_STATUS_UNUSED);
        userCoupon.setExpireTime(LocalDateTime.now().plusDays(Constants.COUPON_VALID_DAYS));
        try {
            userCouponRepository.saveAndFlush(userCoupon);
        } catch (DataIntegrityViolationException ex) {
            // 并发重复领取被唯一索引拦下；异常会导致整个事务回滚，发行量也不会被多扣
            throw new BusinessException(400, "您已领取过");
        }
    }

    /** 我的可用优惠券：过滤已过期，并批量补全模板信息 */
    @Transactional(readOnly = true)
    public List<UserCouponView> myCoupons(Long userId) {
        List<UserCoupon> mine = userCouponRepository
                .findByUserIdAndStatusAndExpireTimeAfter(userId, Constants.COUPON_STATUS_UNUSED, LocalDateTime.now());
        if (mine.isEmpty()) {
            return List.of();
        }
        List<Long> couponIds = mine.stream().map(UserCoupon::getCouponId).distinct().toList();
        Map<Long, Coupon> couponMap = couponRepository.findAllById(couponIds).stream()
                .collect(Collectors.toMap(Coupon::getId, Function.identity()));

        return mine.stream()
                .map(uc -> UserCouponView.from(uc, couponMap.get(uc.getCouponId())))
                .toList();
    }
}
