package com.qinuan.common.error;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 通用系统级错误码（前缀 SYS），对应技术方案 8.6.4 的“通用系统”分组。
 *
 * <p>业务模块错误码（AUTH/MEMBER/ORDER/PAY/POINT 等）由各服务参照
 * {@link ErrorCode} 自定义枚举维护，不要堆到本枚举里。
 */
@Getter
public enum CommonErrorCode implements ErrorCode {

    /** 成功（一般不直接用于异常，仅作统一占位）。 */
    SUCCESS("SUCCESS", "ok", HttpStatus.OK.value()),

    /** 参数校验失败：缺字段、格式错误、非法参数。 */
    PARAM_INVALID("SYS-400", "请求参数错误", HttpStatus.BAD_REQUEST.value()),

    /** 未认证：Token 缺失或失效。 */
    UNAUTHORIZED("SYS-401", "未认证或登录已失效", HttpStatus.UNAUTHORIZED.value()),

    /** 无权限：角色不足、资源越权。 */
    FORBIDDEN("SYS-403", "没有访问权限", HttpStatus.FORBIDDEN.value()),

    /** 资源不存在。 */
    NOT_FOUND("SYS-404", "资源不存在", HttpStatus.NOT_FOUND.value()),

    /** 状态冲突：重复提交、状态不允许变更。 */
    CONFLICT("SYS-409", "资源状态冲突", HttpStatus.CONFLICT.value()),

    /** 请求过频：触发限流。 */
    TOO_MANY_REQUESTS("SYS-429", "请求过于频繁，请稍后再试", HttpStatus.TOO_MANY_REQUESTS.value()),

    /** 未预期的系统内部异常，统一兜底，不向外暴露细节。 */
    INTERNAL_ERROR("SYS-500", "系统繁忙，请稍后再试", HttpStatus.INTERNAL_SERVER_ERROR.value()),

    /** 下游依赖（第三方/其他服务）不可用或超时。 */
    DEPENDENCY_ERROR("SYS-503", "依赖服务暂不可用", HttpStatus.SERVICE_UNAVAILABLE.value());

    private final String code;
    private final String message;
    private final int httpStatus;

    CommonErrorCode(String code, String message, int httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }
}
