package com.kr.mall.service;

import com.kr.mall.common.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录失败限流。
 * <p>
 * 键为「用户名 + 客户端 IP」：不同账号互不影响，同一账号从同一出口连续撞库会被挡住。
 * 窗口内失败次数达到上限后，在窗口结束前一律返回 429；成功登录立即清零。
 * <p>
 * 存储两种模式：
 * <ul>
 *     <li>memory：单实例开发默认，零依赖；</li>
 *     <li>redis：多实例共享同一份计数，生产必须使用。</li>
 * </ul>
 * Redis 不可用时降级为进程内计数并记录警告，保证登录接口不被缓存故障拖垮。
 * 不信任 X-Forwarded-For（可伪造），因此使用容器/连接对端地址。
 */
@Component
public class LoginThrottle {

    private static final Logger log = LoggerFactory.getLogger(LoginThrottle.class);
    private static final String KEY_PREFIX = "login:fail:";

    private final int maxFailures;
    private final Duration window;
    private final boolean redisMode;
    private final StringRedisTemplate redisTemplate;
    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    public LoginThrottle(@Value("${app.auth.login-max-failures:5}") int maxFailures,
                         @Value("${app.auth.login-lock-minutes:5}") long lockMinutes,
                         @Value("${app.auth.throttle-store:memory}") String store,
                         StringRedisTemplate redisTemplate) {
        this.maxFailures = Math.max(1, maxFailures);
        this.window = Duration.ofMinutes(Math.max(1, lockMinutes));
        this.redisMode = "redis".equalsIgnoreCase(store);
        this.redisTemplate = redisTemplate;
    }

    /** 超过失败上限时抛出 429，调用方不再执行口令校验 */
    public void ensureAllowed(String username, String clientIp) {
        String key = key(username, clientIp);
        if (redisMode) {
            Integer failures = readRedisFailures(key);
            if (failures != null) {
                if (failures >= maxFailures) {
                    throw throttled();
                }
                return;
            }
            // Redis 不可用时继续检查内存计数
        }
        Attempt attempt = attempts.get(key);
        if (attempt != null && !attempt.expired(window) && attempt.failures >= maxFailures) {
            throw throttled();
        }
    }

    /** 记录一次失败；窗口过期后从 1 重新计数 */
    public void recordFailure(String username, String clientIp) {
        String key = key(username, clientIp);
        if (redisMode && writeRedisFailure(key)) {
            return;
        }
        attempts.compute(key, (ignored, current) -> {
            if (current == null || current.expired(window)) {
                return new Attempt(Instant.now(), 1);
            }
            return new Attempt(current.windowStart(), current.failures() + 1);
        });
    }

    /** 登录成功后清除该账号的失败计数 */
    public void clear(String username, String clientIp) {
        String key = key(username, clientIp);
        attempts.remove(key);
        if (redisMode) {
            try {
                redisTemplate.delete(key);
            } catch (RuntimeException ex) {
                log.warn("清理登录失败计数失败：{}", ex.getMessage());
            }
        }
    }

    /** 定期清理过期条目，避免大量一次性用户名把内存撑大 */
    @Scheduled(fixedDelay = 600_000)
    public void evictExpired() {
        attempts.entrySet().removeIf(entry -> entry.getValue().expired(window));
    }

    private Integer readRedisFailures(String key) {
        try {
            String value = redisTemplate.opsForValue().get(key);
            return value == null ? 0 : Integer.parseInt(value);
        } catch (RuntimeException ex) {
            log.warn("登录限流 Redis 不可用，降级为进程内计数：{}", ex.getMessage());
            return null;
        }
    }

    /** Redis 写入成功返回 true；异常时返回 false，由调用方落内存 */
    private boolean writeRedisFailure(String key) {
        try {
            Long count = redisTemplate.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redisTemplate.expire(key, window);
            }
            return true;
        } catch (RuntimeException ex) {
            log.warn("登录限流 Redis 写入失败，降级为进程内计数：{}", ex.getMessage());
            return false;
        }
    }

    private BusinessException throttled() {
        return new BusinessException(429,
                "尝试过于频繁，请 " + window.toMinutes() + " 分钟后再试");
    }

    private String key(String username, String clientIp) {
        String normalizedUsername = username == null ? "" : username.trim().toLowerCase();
        return KEY_PREFIX + normalizedUsername + "@" + (clientIp == null ? "" : clientIp);
    }

    private record Attempt(Instant windowStart, int failures) {
        boolean expired(Duration window) {
            return Instant.now().isAfter(windowStart.plus(window));
        }
    }
}
