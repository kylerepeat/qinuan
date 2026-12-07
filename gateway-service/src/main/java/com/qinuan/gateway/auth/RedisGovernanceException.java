package com.qinuan.gateway.auth;

/**
 * 网关治理依赖（Redis）访问异常。
 *
 * <p>过滤器捕获本异常后按 {@code qinuan.gateway.security.fail-open-on-redis-error}
 * 决定放行（fail-open）还是拒绝（fail-closed），决策点集中、语义明确。
 */
public class RedisGovernanceException extends RuntimeException {

    public RedisGovernanceException(String message, Throwable cause) {
        super(message, cause);
    }
}
