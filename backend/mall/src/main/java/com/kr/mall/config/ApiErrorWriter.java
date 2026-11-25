package com.kr.mall.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * 拦截器在 Spring MVC 之外直接写错误响应。
 * <p>
 * 响应体保持与原手写 JSON 完全一致：只有 {@code code} 和 {@code message}，
 * 不引入 {@link com.kr.mall.common.Result}（它会多序列化一个 {@code data:null} 字段）。
 * 用 ObjectMapper 而不是字符串拼接，避免文案含引号时生成非法 JSON。
 */
final class ApiErrorWriter {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private ApiErrorWriter() {
    }

    /** 写出错误响应并返回 false，便于拦截器直接 {@code return ApiErrorWriter.write(...)} */
    static boolean write(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        MAPPER.writeValue(response.getWriter(), new ErrorBody(status, message));
        return false;
    }

    /** 与 Result 的两个对外字段保持一致，但不含 data */
    private record ErrorBody(int code, String message) {
    }
}
