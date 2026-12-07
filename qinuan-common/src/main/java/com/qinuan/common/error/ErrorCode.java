package com.qinuan.common.error;

/**
 * 业务错误码抽象。
 *
 * <p>编码规则见技术方案 8.6.3：{@code 模块前缀 + 场景编号 + 错误序号}，
 * 例如 {@code AUTH-001}、{@code ORDER-003}。各业务服务通过实现本接口的枚举
 * 维护自己模块的错误码，公共系统错误统一放在 {@link CommonErrorCode}（前缀 SYS）。
 *
 * <p>设计为接口而非直接依赖枚举，是为了让业务模块可以按领域自定义错误码集合，
 * 同时全局异常处理器只依赖本抽象，避免公共包反向依赖业务包。
 */
public interface ErrorCode {

    /**
     * 业务错误码字符串，如 {@code SYS-500}、{@code POINT-005}。
     */
    String getCode();

    /**
     * 可对外展示的错误提示，不得包含堆栈、SQL、密钥等内部细节。
     */
    String getMessage();

    /**
     * 对应的 HTTP 状态码，支撑“HTTP 状态码 + 业务错误码”双层表达（技术方案 8.6.1）。
     */
    int getHttpStatus();
}
