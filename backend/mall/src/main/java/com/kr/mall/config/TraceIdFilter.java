package com.kr.mall.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 请求追踪：为每个请求分配 traceId，写入日志 MDC 并回写响应头 X-Request-Id。
 * <p>
 * 为什么要做：线上排查"用户说下单失败"时，只有能把前端看到的请求和日志对上，才查得动。
 * 前端做下单幂等时已经会带 X-Request-Id，这里直接复用同一个值，日志里就能看到幂等键。
 * <p>
 * 脱敏约束：只记录 method、URI（不含查询串）、状态码与耗时；
 * 不记录请求头、请求体、响应体——避免把 token、口令、手机号写进日志。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Request-Id";
    public static final String MDC_KEY = "traceId";

    /** 只接受安全字符，避免把任意字符串塞进日志（日志注入） */
    private static final Pattern SAFE_TRACE_ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    private static final Logger log = LoggerFactory.getLogger(TraceIdFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String incoming = request.getHeader(HEADER);
        String traceId = (incoming != null && SAFE_TRACE_ID.matcher(incoming).matches())
                ? incoming
                : UUID.randomUUID().toString();

        MDC.put(MDC_KEY, traceId);
        response.setHeader(HEADER, traceId);
        long start = System.currentTimeMillis();
        try {
            filterChain.doFilter(request, response);
        } finally {
            long costMillis = System.currentTimeMillis() - start;
            String uri = request.getRequestURI();
            if (uri != null && uri.startsWith("/api/")) {
                // 只记方法 + 路径 + 状态 + 耗时；不记查询串与请求体
                log.info("{} {} -> {} ({}ms)", request.getMethod(), uri, response.getStatus(), costMillis);
            }
            MDC.remove(MDC_KEY);
        }
    }
}
