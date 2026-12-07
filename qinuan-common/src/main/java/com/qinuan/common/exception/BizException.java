package com.qinuan.common.exception;

import com.qinuan.common.error.CommonErrorCode;
import com.qinuan.common.error.ErrorCode;
import lombok.Getter;

/**
 * 业务异常。
 *
 * <p>所有可预期的业务失败（余额不足、状态不允许变更、资源不存在等）都应抛出本异常，
 * 由 {@code GlobalExceptionHandler} 统一映射为“HTTP 状态码 + 业务错误码”响应，
 * 业务代码不要自己 try/catch 后拼装错误响应。
 */
@Getter
public class BizException extends RuntimeException {

    /** 关联的错误码，决定响应中的 code 与 HTTP 状态。 */
    private final transient ErrorCode errorCode;

    public BizException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public BizException(ErrorCode errorCode, String customMessage) {
        super(customMessage);
        this.errorCode = errorCode;
    }

    public BizException(ErrorCode errorCode, String customMessage, Throwable cause) {
        super(customMessage, cause);
        this.errorCode = errorCode;
    }

    /**
     * 便捷构造：仅自定义提示，HTTP 状态默认按 {@link CommonErrorCode#INTERNAL_ERROR} 处理。
     * 一般不建议使用，优先传入语义明确的业务错误码枚举。
     */
    public BizException(String message) {
        super(message);
        this.errorCode = CommonErrorCode.INTERNAL_ERROR;
    }
}
