package com.qinuan.gateway.error;

import com.qinuan.common.error.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 网关接入治理错误码（模块前缀 GW，技术方案 8.6.3 分段编码规则）。
 *
 * <p>只承载网关层可判定的失败：认证、跨域、风控、限流、防重放、下游不可达。
 * 业务错误码（AUTH/MEMBER/ORDER 等）由下游服务返回，网关不代为编造。
 * 通用语义仍复用 {@link com.qinuan.common.error.CommonErrorCode}（SYS 前缀）。
 */
@Getter
public enum GatewayErrorCode implements ErrorCode {

    /** 缺少认证头或 Bearer 格式非法。 */
    TOKEN_MISSING("GW-401", "缺少访问令牌或令牌格式错误", HttpStatus.UNAUTHORIZED.value()),

    /** JWT 解析失败、签名错误、已过期。 */
    TOKEN_INVALID("GW-402", "访问令牌无效或已过期", HttpStatus.UNAUTHORIZED.value()),

    /** 令牌在 Redis 会话中不存在（已登出/异地踢下线）。 */
    SESSION_NOT_FOUND("GW-403", "登录会话不存在或已失效，请重新登录", HttpStatus.UNAUTHORIZED.value()),

    /** 令牌 jti 命中 Redis 黑名单。 */
    TOKEN_BLACKLISTED("GW-404", "令牌已被吊销", HttpStatus.UNAUTHORIZED.value()),

    /** JWT 身份域与路由入口不匹配，跨身份域访问直接拒绝（技术方案 6.5.2）。 */
    IDENTITY_DOMAIN_MISMATCH("GW-405", "身份域与访问入口不匹配，禁止跨域访问", HttpStatus.FORBIDDEN.value()),

    /** 内部接口 /internal/** 禁止从网关外部访问。 */
    INTERNAL_PATH_BLOCKED("GW-406", "内部接口不对外开放", HttpStatus.FORBIDDEN.value()),

    /** 命中 IP 黑名单。 */
    IP_BLOCKED("GW-407", "来源 IP 已被封禁", HttpStatus.FORBIDDEN.value()),

    /** 时间戳缺失/超出允许窗口（技术方案 8.5.3）。 */
    TIMESTAMP_INVALID("GW-408", "请求时间戳无效或已超时", HttpStatus.BAD_REQUEST.value()),

    /** nonce 缺失或在窗口期内重复（防重放，技术方案 8.5.3）。 */
    NONCE_DUPLICATED("GW-409", "重复请求已被拦截", HttpStatus.CONFLICT.value()),

    /** 触发网关限流（技术方案 11.3.2，HTTP 429）。 */
    RATE_LIMITED("GW-429", "请求过于频繁，请稍后再试", HttpStatus.TOO_MANY_REQUESTS.value()),

    /** 网关依赖的 Redis 不可用且策略要求 fail-closed。 */
    GOVERNANCE_DEPENDENCY_DOWN("GW-510", "接入治理依赖暂不可用", HttpStatus.SERVICE_UNAVAILABLE.value()),

    /** 下游服务无可用实例或连接失败（502/503/504 语义，技术方案 8.6.2）。 */
    UPSTREAM_UNAVAILABLE("GW-503", "下游服务暂不可用", HttpStatus.SERVICE_UNAVAILABLE.value());

    private final String code;
    private final String message;
    private final int httpStatus;

    GatewayErrorCode(String code, String message, int httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }
}
