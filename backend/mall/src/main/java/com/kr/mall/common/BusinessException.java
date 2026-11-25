package com.kr.mall.common;

/**
 * 业务异常：表示"请求本身不合法或业务规则拒绝"，需要回滚事务并返回明确错误码。
 * <p>
 * 只在事务方法内抛出，配合 {@link GlobalExceptionHandler} 统一转换为 Result。
 * 与 RuntimeException 的区别：它永远不会被当作"系统故障"记 error 级日志。
 */
public class BusinessException extends RuntimeException {

    /** 业务错误码，语义与 Result.code 一致（400 参数/业务拒绝、403 越权、409 冲突） */
    private final int code;

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
