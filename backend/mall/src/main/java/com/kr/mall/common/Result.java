package com.kr.mall.common;

/**
 * 统一 API 返回结构。
 * <p>
 * 所有 Controller 都返回该对象，前端按 code 判断业务是否成功：
 * <ul>
 *     <li>code = 200  -> 成功，data 中承载业务数据</li>
 *     <li>code != 200 -> 失败，message 中为错误提示</li>
 * </ul>
 *
 * @param <T> 业务数据类型
 */
public class Result<T> {
    /** 业务状态码：200 成功，4xx 客户端错误，5xx 服务端错误 */
    private final Integer code;

    /** 提示信息（成功为 "ok"，失败为具体原因） */
    private final String message;

    /** 业务数据，失败时为 null */
    private final T data;

    public Result(Integer code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    /** 成功返回（带数据） */
    public static <T> Result<T> success(T data) {
        return new Result<>(200, "ok", data);
    }

    /** 成功返回（无数据） */
    public static <T> Result<T> success() { return success(null); }

    /** 失败返回 */
    public static <T> Result<T> error(Integer code, String message) {
        return new Result<>(code, message, null);
    }

    public Integer getCode() { return code; }
    public String getMessage() { return message; }
    public T getData() { return data; }
}
