package com.qinuan.gateway.auth;

import lombok.Builder;
import lombok.Getter;

/**
 * 网关鉴权通过后的认证上下文，在过滤器链内通过 exchange 属性传递，
 * 并由 {@code AuthenticationFilter} 固化为下游透传请求头。
 */
@Getter
@Builder
public class AuthenticationContext {

    /** JWT 唯一 ID。 */
    private final String jti;

    /** 身份域。 */
    private final IdentityDomain domain;

    /** 登录主体 ID。 */
    private final String subjectId;

    /** 登录账号。 */
    private final String username;

    /** 令牌版本号（可为空，认证服务未启用版本控制时不校验）。 */
    private final Long tokenVersion;

    /** 令牌过期时间（毫秒时间戳）。 */
    private final Long expiresAt;
}
