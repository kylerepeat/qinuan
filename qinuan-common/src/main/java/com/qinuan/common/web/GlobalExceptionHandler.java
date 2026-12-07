package com.qinuan.common.web;

import com.qinuan.common.error.CommonErrorCode;
import com.qinuan.common.exception.BizException;
import com.qinuan.common.response.R;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;

import java.util.stream.Collectors;

/**
 * 全局异常处理器。
 *
 * <p>落实技术方案 8.6.6 的异常处理规范：
 * <ol>
 *   <li>业务异常 {@link BizException} 映射为明确业务错误码；</li>
 *   <li>参数校验异常统一转换为标准参数错误响应（SYS-400）；</li>
 *   <li>资源不存在 / 方法不支持映射为对应 HTTP 语义；</li>
 *   <li>未知异常统一落到 SYS-500，并记录完整日志；</li>
 *   <li>对外不泄露堆栈、SQL、密钥，仅返回可理解的提示。</li>
 * </ol>
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 业务异常：可预期失败，按错误码自带的 HTTP 状态返回。
     */
    @ExceptionHandler(BizException.class)
    public ResponseEntity<R<Void>> handleBiz(BizException ex, HttpServletRequest request) {
        log.warn("业务异常 path={} code={} message={}",
                request.getRequestURI(), ex.getErrorCode().getCode(), ex.getMessage());
        R<Void> body = R.fail(ex.getErrorCode().getCode(), ex.getMessage());
        return ResponseEntity.status(ex.getErrorCode().getHttpStatus()).body(body);
    }

    /**
     * @RequestBody 校验失败（@Valid 标注的请求体）。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<R<Void>> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                HttpServletRequest request) {
        String detail = ex.getBindingResult().getFieldErrors().stream()
                .map(this::formatFieldError)
                .collect(Collectors.joining("; "));
        return paramError(request, detail);
    }

    /**
     * 表单/对象绑定校验失败。
     */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<R<Void>> handleBind(BindException ex, HttpServletRequest request) {
        String detail = ex.getBindingResult().getFieldErrors().stream()
                .map(this::formatFieldError)
                .collect(Collectors.joining("; "));
        return paramError(request, detail);
    }

    /**
     * 方法参数 / 路径变量上的约束校验失败（@Validated 标注在 Controller 上）。
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<R<Void>> handleConstraintViolation(ConstraintViolationException ex,
                                                              HttpServletRequest request) {
        String detail = ex.getConstraintViolations().stream()
                .map(this::formatConstraintViolation)
                .collect(Collectors.joining("; "));
        return paramError(request, detail);
    }

    /**
     * 缺少必填请求参数。
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<R<Void>> handleMissingParam(MissingServletRequestParameterException ex,
                                                       HttpServletRequest request) {
        return paramError(request, "缺少必填参数: " + ex.getParameterName());
    }

    /**
     * 参数类型不匹配（如 id 传了非数字）。
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<R<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
                                                       HttpServletRequest request) {
        return paramError(request, "参数类型错误: " + ex.getName());
    }

    /**
     * 请求体不可读 / JSON 格式错误。
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<R<Void>> handleNotReadable(HttpMessageNotReadableException ex,
                                                     HttpServletRequest request) {
        return paramError(request, "请求体格式错误或缺失");
    }

    /**
     * 接口不存在。需配合配置 spring.mvc.throw-exception-if-no-handler-found=true 才会抛出。
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<R<Void>> handleNoHandler(NoHandlerFoundException ex, HttpServletRequest request) {
        log.warn("接口不存在 path={}", request.getRequestURI());
        R<Void> body = R.fail(CommonErrorCode.NOT_FOUND.getCode(), "接口不存在: " + request.getRequestURI());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    /**
     * HTTP 方法不支持。
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<R<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex,
                                                            HttpServletRequest request) {
        log.warn("请求方法不支持 path={} method={}", request.getRequestURI(), ex.getMethod());
        R<Void> body = R.fail(CommonErrorCode.PARAM_INVALID.getCode(), "不支持的请求方法: " + ex.getMethod());
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(body);
    }

    /**
     * 兜底：所有未捕获异常统一落 SYS-500，记录完整堆栈用于排障，对外只返回通用提示。
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<R<Void>> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("未捕获异常 path={} method={}", request.getRequestURI(), request.getMethod(), ex);
        R<Void> body = R.fail(CommonErrorCode.INTERNAL_ERROR);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
    }

    private ResponseEntity<R<Void>> paramError(HttpServletRequest request, String detail) {
        String message = CommonErrorCode.PARAM_INVALID.getMessage();
        if (detail != null && !detail.isBlank()) {
            message = message + ": " + detail;
        }
        log.warn("参数校验失败 path={} detail={}", request.getRequestURI(), detail);
        R<Void> body = R.fail(CommonErrorCode.PARAM_INVALID.getCode(), message);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    private String formatFieldError(FieldError fieldError) {
        return fieldError.getField() + " " + fieldError.getDefaultMessage();
    }

    private String formatConstraintViolation(ConstraintViolation<?> violation) {
        return violation.getPropertyPath() + " " + violation.getMessage();
    }
}
