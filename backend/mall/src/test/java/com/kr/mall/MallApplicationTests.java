package com.kr.mall;

import org.junit.jupiter.api.Test;

/**
 * 上下文冒烟测试：确认所有 Bean 能在测试 profile 下装配成功。
 * <p>
 * 继承 {@link ApiTestBase} 而不是自己写 @SpringBootTest，
 * 是为了和其他测试共享同一个 Spring 上下文（配置一致才会命中上下文缓存），
 * 避免多个上下文各自建/删同一份 H2 内存库导致 "Table not found"。
 */
class MallApplicationTests extends ApiTestBase {

    @Test
    void contextLoads() {
    }

}
