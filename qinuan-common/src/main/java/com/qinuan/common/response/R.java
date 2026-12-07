package com.qinuan.common.response;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.qinuan.common.error.CommonErrorCode;
import com.qinuan.common.error.ErrorCode;
import com.qinuan.common.web.RequestIdContextHolder;
import lombok.Getter;

import java.time.OffsetDateTime;

/**
 * 七暖统一响应结构。
 *
 * <p>对应技术方案 8.1.5 的统一响应约定：
 * <pre>
 * { "code": "SUCCESS", "message": "ok", "requestId": "...", "data": {}, "timestamp": "..." }
 * </pre>
 *
 * <p>所有对外接口（含内部服务接口）都必须返回本结构，不允许 Controller 直接返回裸对象，
 * 便于多端与网关统一按 {@code code} 处理业务结果。
 *
 * @param <T> 业务数据类型
 */
@Getter
@JsonInclude(JsonInclude.Include.ALWAYS)
public class R<T> {

    /** 成功业务码，全平台统一。 */
    public static final String SUCCESS_CODE = "SUCCESS";

    /** 成功提示语，全平台统一。 */
    public static final String SUCCESS_MESSAGE = "ok";

    /** 业务错误码：成功为 {@link #SUCCESS_CODE}，失败为分段业务错误码（如 ORDER-003）。 */
    private final String code;

    /** 提示信息：成功为 ok，失败为可对外展示的错误描述，不得包含堆栈/SQL/密钥。 */
    private final String message;

    /** 链路追踪 ID，由 RequestIdFilter 生成或透传，全链路一致。 */
    private final String requestId;

    /** 业务数据；失败场景固定为 null。 */
    private final T data;

    /** 响应生成时间，ISO 8601 带时区字符串。 */
    private final OffsetDateTime timestamp;

    private R(String code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
        this.requestId = RequestIdContextHolder.getRequestId();
        this.timestamp = OffsetDateTime.now();
    }

    /**
     * 成功返回（带数据）。
     */
    public static <T> R<T> ok(T data) {
        return new R<>(SUCCESS_CODE, SUCCESS_MESSAGE, data);
    }

    /**
     * 成功返回（无数据）。
     */
    public static <T> R<T> ok() {
        return new R<>(SUCCESS_CODE, SUCCESS_MESSAGE, null);
    }

    /**
     * 失败返回：基于标准错误码。
     */
    public static <T> R<T> fail(ErrorCode errorCode) {
        return new R<>(errorCode.getCode(), errorCode.getMessage(), null);
    }

    /**
     * 失败返回：标准错误码 + 自定义提示（用于拼接上下文信息）。
     */
    public static <T> R<T> fail(ErrorCode errorCode, String customMessage) {
        return new R<>(errorCode.getCode(), customMessage, null);
    }

    /**
     * 失败返回：显式错误码与提示（供全局异常处理器等底层场景使用）。
     */
    public static <T> R<T> fail(String code, String message) {
        return new R<>(code, message, null);
    }

    /**
     * 便捷判断：当前响应是否业务成功。
     * 仅用于服务端代码判断，不参与 JSON 序列化（响应结构严格对齐技术方案 8.1.5）。
     */
    @JsonIgnore
    public boolean isSuccess() {
        return SUCCESS_CODE.equals(this.code) || CommonErrorCode.SUCCESS.getCode().equals(this.code);
    }
}
