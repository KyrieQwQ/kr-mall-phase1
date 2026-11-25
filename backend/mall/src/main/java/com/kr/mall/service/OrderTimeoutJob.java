package com.kr.mall.service;

import com.kr.mall.entity.Order;
import com.kr.mall.entity.OrderStatus;
import com.kr.mall.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 超时未支付自动关单。
 * <p>
 * 为什么必须有：下单即预占库存，如果用户一直不支付，库存会被永久占住（超卖的反面）。
 * 这里按固定频率扫描 PENDING 且超时的订单，走与用户取消完全相同的
 * {@link OrderCancellationService}，因此库存回补与退券行为一致。
 * <p>
 * 配置：
 * <ul>
 *     <li>app.order.pending-timeout-minutes：未支付保留时长，默认 30 分钟；</li>
 *     <li>app.order.timeout-scan-interval-ms：扫描间隔，默认 60000ms。</li>
 * </ul>
 * 注意：单实例部署下直接可用；多实例部署应改用分布式调度（ShedLock/XXL-Job）或只在主节点启用，
 * 否则多个实例会同时扫描（取消逻辑本身是幂等的，不会重复回补，只是浪费资源）。
 */
@Component
public class OrderTimeoutJob {

    private static final Logger log = LoggerFactory.getLogger(OrderTimeoutJob.class);
    private static final String LOCK_NAME = "order-timeout-scan";

    private final OrderRepository orderRepository;
    private final OrderCancellationService cancellationService;
    private final SchedulerLock schedulerLock;

    @Value("${app.order.pending-timeout-minutes:30}")
    private long pendingTimeoutMinutes;

    public OrderTimeoutJob(OrderRepository orderRepository,
                           OrderCancellationService cancellationService,
                           SchedulerLock schedulerLock) {
        this.orderRepository = orderRepository;
        this.cancellationService = cancellationService;
        this.schedulerLock = schedulerLock;
    }

    @Scheduled(fixedDelayString = "${app.order.timeout-scan-interval-ms:60000}", initialDelay = 15000)
    public void cancelExpiredOrders() {
        // 多实例下只让抢到锁的实例扫描；单机 / 未启用锁时直接执行
        if (!schedulerLock.tryLock(LOCK_NAME)) {
            log.debug("其他实例正在执行超时关单，本轮跳过");
            return;
        }
        try {
            doCancelExpiredOrders();
        } finally {
            schedulerLock.unlock(LOCK_NAME);
        }
    }

    private void doCancelExpiredOrders() {
        LocalDateTime deadline = LocalDateTime.now().minusMinutes(pendingTimeoutMinutes);
        // 按创建时间升序只取一页：积压大量订单时也不会一次性把表读进内存；
        // 未处理完的订单会在下一轮继续被扫描到。
        List<Order> expired = orderRepository.findByStatusAndCreatedAtBefore(
                OrderStatus.PENDING, deadline,
                PageRequest.of(0, 200, Sort.by(Sort.Direction.ASC, "createdAt")));
        if (expired.isEmpty()) {
            return;
        }
        int cancelled = 0;
        for (Order order : expired) {
            try {
                if (cancellationService.cancelBySystem(order.getId())) {
                    cancelled++;
                }
            } catch (RuntimeException ex) {
                // 单个订单失败不影响其他订单；下一轮会再次尝试
                log.warn("超时关单失败：orderId={}", order.getId(), ex);
            }
        }
        log.info("超时关单完成：扫描 {} 单，实际取消 {} 单（阈值 {} 分钟）",
                expired.size(), cancelled, pendingTimeoutMinutes);
    }
}
