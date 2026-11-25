package com.kr.mall.config;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

/**
 * 幂等存储的 Redis 实现（生产必须使用）。
 * <p>
 * 用 SET key value NX EX ttl 保证占位的原子性：并发请求只有一个能拿到锁，
 * 其余请求看到 PENDING/DONE 后按幂等语义返回。
 * <p>
 * 依赖 app.idempotency.store=redis。启动时会探测连接：
 * 连不上直接启动失败并给出可执行的处置建议，避免"应用起来了、一下单才 500"。
 */
@Component
@ConditionalOnProperty(name = "app.idempotency.store", havingValue = "redis")
public class RedisIdempotencyStore implements IdempotencyStore {

    private final StringRedisTemplate redis;

    public RedisIdempotencyStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /**
     * 启动自检：Redis 不可用就让应用启动失败。
     * 这里故意不降级到内存实现——静默降级会让多实例部署失去幂等保护。
     */
    @PostConstruct
    void verifyConnection() {
        try {
            redis.execute((RedisCallback<String>) org.springframework.data.redis.connection.RedisConnection::ping);
        } catch (RuntimeException ex) {
            throw new IllegalStateException(
                    "幂等存储配置为 redis，但无法连接 Redis（" + ex.getMessage() + "）。"
                            + "请启动 Redis 并检查 REDIS_HOST/REDIS_PORT；"
                            + "若只是本地开发，设置 IDEMPOTENCY_STORE=memory 即可（仅限单机）", ex);
        }
    }

    @Override
    public boolean tryAcquire(String key, String value, Duration ttl) {
        return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key, value, ttl));
    }

    @Override
    public Optional<String> get(String key) {
        return Optional.ofNullable(redis.opsForValue().get(key));
    }

    @Override
    public void set(String key, String value, Duration ttl) {
        redis.opsForValue().set(key, value, ttl);
    }

    @Override
    public void release(String key) {
        redis.delete(key);
    }
}
