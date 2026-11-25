package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import com.kr.mall.config.IdempotencyStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.Optional;

/**
 * 下单幂等控制。
 * <p>
 * 键：{@code idem:checkout:{userId}:{requestId}}，requestId 由前端在每次提交时生成并通过
 * X-Request-Id 传入。状态只有两种：
 * <ul>
 *     <li>PENDING —— 正在处理，重复请求应返回"处理中"；</li>
 *     <li>DONE:&lt;orderId&gt; —— 已成功，重复请求直接返回同一订单。</li>
 * </ul>
 * 关键点：DONE 标记必须**在事务提交之后**写入。若在提交前写，一旦提交失败，
 * 客户端重试会拿到一个并不存在的订单。因此这里注册事务同步回调：
 * afterCommit 写 DONE，回滚则释放占位，让客户端可以安全重试。
 */
@Service
public class CheckoutIdempotencyService {

    private static final Logger log = LoggerFactory.getLogger(CheckoutIdempotencyService.class);
    private static final String PENDING = "PENDING";
    private static final String DONE_PREFIX = "DONE:";

    private final IdempotencyStore store;
    private final Duration ttl;

    public CheckoutIdempotencyService(IdempotencyStore store,
                                      @Value("${app.idempotency.ttl-seconds:1800}") long ttlSeconds) {
        this.store = store;
        this.ttl = Duration.ofSeconds(ttlSeconds);
    }

    /** 占位成功返回 true；已有同 key 记录（处理中或已完成）返回 false */
    public boolean acquire(Long userId, String requestId) {
        try {
            return store.tryAcquire(key(userId, requestId), PENDING, ttl);
        } catch (DataAccessException ex) {
            throw unavailable(ex);
        }
    }

    /** 若该请求已完成，返回已生成的订单 ID；否则 empty */
    public Optional<Long> findCompletedOrderId(Long userId, String requestId) {
        String key = key(userId, requestId);
        Optional<String> value;
        try {
            value = store.get(key);
        } catch (DataAccessException ex) {
            throw unavailable(ex);
        }
        return value
                .filter(v -> v.startsWith(DONE_PREFIX))
                .flatMap(v -> {
                    try {
                        return Optional.of(Long.valueOf(v.substring(DONE_PREFIX.length())));
                    } catch (NumberFormatException ex) {
                        log.warn("幂等键内容异常，按未完成处理：key={}", key);
                        return Optional.empty();
                    }
                });
    }

    /**
     * 幂等存储不可用（Redis 掉线等）：返回 503 语义。
     * 不降级为"跳过幂等"——那会让重复下单悄悄生效。
     */
    private BusinessException unavailable(DataAccessException ex) {
        log.error("幂等存储不可用，下单已拒绝", ex);
        return new BusinessException(503, "幂等校验服务暂不可用，请稍后重试");
    }

    /**
     * 事务提交后写入最终结果；事务回滚则释放占位。
     * 必须在事务同步激活时调用（当前下单方法标注了 @Transactional）。
     */
    public void completeAfterCommit(Long userId, String requestId, Long orderId) {
        String key = key(userId, requestId);
        String value = DONE_PREFIX + orderId;
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            // 兜底：无事务上下文时立即写入
            store.set(key, value, ttl);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    store.set(key, value, ttl);
                } catch (RuntimeException ex) {
                    // 幂等标记写失败不影响已提交的订单，只降低去重能力
                    log.warn("幂等结果写入失败，key={}", key, ex);
                }
            }

            @Override
            public void afterCompletion(int status) {
                if (status != TransactionSynchronization.STATUS_COMMITTED) {
                    safeRelease(key);
                }
            }
        });
    }

    /** 释放占位，允许客户端重试 */
    public void release(Long userId, String requestId) {
        safeRelease(key(userId, requestId));
    }

    private void safeRelease(String key) {
        try {
            store.release(key);
        } catch (RuntimeException ex) {
            log.warn("幂等占位释放失败，key={}", key, ex);
        }
    }

    private String key(Long userId, String requestId) {
        return "idem:checkout:" + userId + ":" + requestId;
    }
}
