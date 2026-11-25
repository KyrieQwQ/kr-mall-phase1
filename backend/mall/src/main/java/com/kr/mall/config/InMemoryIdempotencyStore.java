package com.kr.mall.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 幂等存储的进程内实现，**仅用于本地开发/测试**（本机没有 Redis 时）。
 * <p>
 * 必须显式设置 app.idempotency.store=memory 才会生效；多实例部署时各节点互不可见，
 * 幂等会失效，因此生产环境禁止使用。
 */
@Component
@ConditionalOnProperty(name = "app.idempotency.store", havingValue = "memory")
public class InMemoryIdempotencyStore implements IdempotencyStore {

    private static final Logger log = LoggerFactory.getLogger(InMemoryIdempotencyStore.class);

    private final Map<String, Entry> store = new ConcurrentHashMap<>();

    private record Entry(String value, long expireAtMillis) {
        boolean expired() {
            return System.currentTimeMillis() > expireAtMillis;
        }
    }

    @PostConstruct
    void warnOnStartup() {
        log.warn("幂等存储使用进程内实现（app.idempotency.store=memory）：仅适用于单机开发/测试，"
                + "多实例部署必须设置为 redis，否则重复下单无法拦截");
    }

    @Override
    public boolean tryAcquire(String key, String value, Duration ttl) {
        long expireAt = System.currentTimeMillis() + ttl.toMillis();
        Entry fresh = new Entry(value, expireAt);
        Entry existing = store.compute(key, (k, old) -> (old == null || old.expired()) ? fresh : old);
        return existing == fresh;
    }

    @Override
    public Optional<String> get(String key) {
        Entry entry = store.get(key);
        if (entry == null) {
            return Optional.empty();
        }
        if (entry.expired()) {
            store.remove(key, entry);
            return Optional.empty();
        }
        return Optional.of(entry.value());
    }

    @Override
    public void set(String key, String value, Duration ttl) {
        store.put(key, new Entry(value, System.currentTimeMillis() + ttl.toMillis()));
    }

    @Override
    public void release(String key) {
        store.remove(key);
    }
}
