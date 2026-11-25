package com.kr.mall.common;

import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 全局异常处理：所有异常统一转换成 {@link Result}，并同步设置正确的 HTTP 状态码。
 * <p>
 * 与旧实现的区别：
 * <ul>
 *     <li>业务异常不再一律返回 HTTP 200。HTTP 状态码与 body.code 对齐，网关/监控/浏览器
 *         都能正确识别失败；前端拦截器同时兼容两种读取方式，不会破坏现有页面。</li>
 *     <li>补齐参数校验、类型转换、缺参、方法不支持、404 等分支，避免这些「客户端错误」
 *         落到兜底分支变成 500。</li>
 *     <li>未预期异常只返回通用文案，堆栈进日志（带 traceId），不把内部信息泄露给客户端。</li>
 * </ul>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 业务异常：预期内的拒绝分支，用 info 级别，避免污染错误告警 */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Result<?>> handleBusiness(BusinessException ex) {
        log.info("业务异常：code={}, message={}", ex.getCode(), ex.getMessage());
        return fail(ex.getCode(), ex.getMessage());
    }

    /** @Valid 请求体校验失败：把所有字段错误一次性返回，前端不用逐条试错 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<?>> handleValidation(MethodArgumentNotValidException ex) {
        String message = joinMessages(ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage), "请求参数校验失败");
        log.info("参数校验失败：{}", message);
        return fail(400, message);
    }

    /** 方法参数上的 @Validated 校验失败（如 @RequestParam 上的约束） */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Result<?>> handleConstraint(ConstraintViolationException ex) {
        String message = joinMessages(ex.getConstraintViolations().stream()
                .map(v -> v.getMessage()), "请求参数不合法");
        log.info("参数约束失败：{}", message);
        return fail(400, message);
    }

    /** 路径/查询参数类型不匹配：例如 ?categoryId=abc */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Result<?>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        log.info("参数类型错误：name={}, value={}", ex.getName(), ex.getValue());
        return fail(400, "参数 " + ex.getName() + " 格式不正确");
    }

    /** 缺少必填查询参数 */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Result<?>> handleMissingParam(MissingServletRequestParameterException ex) {
        log.info("缺少请求参数：{}", ex.getParameterName());
        return fail(400, "缺少必填参数：" + ex.getParameterName());
    }

    /** 请求体不是合法 JSON */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<?>> handleUnreadableBody(HttpMessageNotReadableException ex) {
        log.info("请求体解析失败：{}", ex.getMessage());
        return fail(400, "请求体格式错误，需为合法 JSON");
    }

    /** Content-Type 不支持 */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<Result<?>> handleMediaType(HttpMediaTypeNotSupportedException ex) {
        log.info("不支持的 Content-Type：{}", ex.getContentType());
        return fail(415, "不支持的 Content-Type，请使用 application/json");
    }

    /** HTTP 方法不支持，例如对只读接口发 POST */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Result<?>> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        log.info("不支持的请求方法：{}", ex.getMethod());
        return fail(405, "不支持的请求方法：" + ex.getMethod());
    }

    /** 静态资源/路由不存在 */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Result<?>> handleNoResource(NoResourceFoundException ex) {
        log.info("资源不存在：{}", ex.getResourcePath());
        return fail(404, "请求的资源不存在");
    }

    /**
     * 唯一索引冲突 / 外键约束失败。
     * 对用户暴露为 409（冲突）而不是 400，提示可以重试或换参数。
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Result<?>> handleDataIntegrity(DataIntegrityViolationException ex) {
        log.warn("数据完整性约束冲突：{}", ex.getMostSpecificCause().getMessage());
        return fail(409, "数据冲突，请刷新后重试");
    }

    /** 乐观锁冲突：并发修改同一行，提示刷新重试 */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<Result<?>> handleOptimisticLock(ObjectOptimisticLockingFailureException ex) {
        log.warn("乐观锁冲突：{}", ex.getMessage());
        return fail(409, "数据已被其他操作修改，请刷新后重试");
    }

    /** 兜底：真正的服务端故障，只记录堆栈，不向客户端泄露细节 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<?>> handleUnexpected(Exception ex) {
        log.error("未处理的异常", ex);
        return fail(500, "服务器内部错误，请稍后重试");
    }

    /** 统一构造错误响应：HTTP 状态由业务码推导，body.code 保留原始业务码 */
    private static ResponseEntity<Result<?>> fail(int code, String message) {
        return ResponseEntity.status(toHttpStatus(code)).body(Result.error(code, message));
    }

    /** 多字段校验消息去空、去重后用中文分号拼接；全部为空时使用兜底文案 */
    private static String joinMessages(Stream<String> messages, String fallback) {
        String joined = messages.filter(m -> m != null && !m.isBlank())
                .distinct()
                .collect(Collectors.joining("；"));
        return joined.isBlank() ? fallback : joined;
    }

    /** 业务码 -> HTTP 状态码；未知的 4xx 一律按 400 处理 */
    private static HttpStatus toHttpStatus(int code) {
        return switch (code) {
            case 400 -> HttpStatus.BAD_REQUEST;
            case 401 -> HttpStatus.UNAUTHORIZED;
            case 403 -> HttpStatus.FORBIDDEN;
            case 404 -> HttpStatus.NOT_FOUND;
            case 405 -> HttpStatus.METHOD_NOT_ALLOWED;
            case 409 -> HttpStatus.CONFLICT;
            case 415 -> HttpStatus.UNSUPPORTED_MEDIA_TYPE;
            case 429 -> HttpStatus.TOO_MANY_REQUESTS;
            case 503 -> HttpStatus.SERVICE_UNAVAILABLE;
            default -> code >= 500 ? HttpStatus.INTERNAL_SERVER_ERROR : HttpStatus.BAD_REQUEST;
        };
    }
}
