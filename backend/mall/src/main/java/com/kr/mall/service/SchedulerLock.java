package com.kr.mall.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * 调度任务分布式锁（Redis SETNX + TTL）。
 * <p>
 * 多实例部署时，同一时刻只允许一个实例执行超时关单扫描。
 * 锁值使用实例唯一 ID，释放时用 Lua 比对，避免误删其他实例后来获取的锁。
 * 锁 TTL 是兜底：实例崩溃时锁会自动过期，不会永久卡住任务。
 * <p>
 * 单机开发 / 测试可关闭（app.scheduler.lock-enabled=false）；
 * Redis 不可用时记录警告并放行，退化为单机行为，避免定时任务整体停摆。
 */
@Component
public class SchedulerLock {

    private static final Logger log = LoggerFactory.getLogger(SchedulerLock.class);

    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class);

    private final StringRedisTemplate redisTemplate;
    private final boolean enabled;
    private final Duration ttl;
    private final String instanceId = UUID.randomUUID().toString();

    public SchedulerLock(StringRedisTemplate redisTemplate,
                         @Value("${app.scheduler.lock-enabled:true}") boolean enabled,
                         @Value("${app.scheduler.lock-ttl-seconds:120}") long ttlSeconds) {
        this.redisTemplate = redisTemplate;
        this.enabled = enabled;
        this.ttl = Duration.ofSeconds(Math.max(10, ttlSeconds));
    }

    /**
     * 尝试获取锁。
     *
     * @return true 表示本实例可以执行；false 表示其他实例正在执行
     */
    public boolean tryLock(String name) {
        if (!enabled) {
            return true;
        }
        try {
            Boolean acquired = redisTemplate.opsForValue()
                    .setIfAbsent(key(name), instanceId, ttl);
            return Boolean.TRUE.equals(acquired);
        } catch (RuntimeException ex) {
            log.warn("调度锁不可用，本轮按单机模式执行：{}", ex.getMessage());
            return true;
        }
    }

    /** 释放锁；只删除自己持有的锁 */
    public void unlock(String name) {
        if (!enabled) {
            return;
        }
        try {
            redisTemplate.execute(UNLOCK_SCRIPT, List.of(key(name)), instanceId);
        } catch (RuntimeException ex) {
            log.warn("调度锁释放失败，将在 TTL 后自动过期：{}", ex.getMessage());
        }
    }

    private String key(String name) {
        return "lock:" + name;
    }
}
