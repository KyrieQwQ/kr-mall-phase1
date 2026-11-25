package com.kr.mall.config;

import java.time.Duration;
import java.util.Optional;

/**
 * 幂等存储抽象：用于"同一请求只处理一次"。
 * <p>
 * 语义要求（所有实现都必须满足）：
 * <ul>
 *     <li>{@link #tryAcquire} 必须是原子的：同一 key 并发调用只允许一个返回 true；</li>
 *     <li>键必须带 TTL，避免异常路径下永久占用；</li>
 *     <li>多实例部署必须使用共享存储（Redis），进程内实现只适用于单机。</li>
 * </ul>
 */
public interface IdempotencyStore {

    /**
     * 原子占位。key 不存在时写入 value 并返回 true；已存在返回 false。
     */
    boolean tryAcquire(String key, String value, Duration ttl);

    /** 读取当前值，不存在返回 empty */
    Optional<String> get(String key);

    /** 覆盖写入（用于把 PENDING 改写为最终结果） */
    void set(String key, String value, Duration ttl);

    /** 删除占位，允许客户端重试 */
    void release(String key);
}
