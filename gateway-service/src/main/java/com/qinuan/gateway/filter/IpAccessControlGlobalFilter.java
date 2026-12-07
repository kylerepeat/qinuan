package com.qinuan.gateway.filter;

import com.qinuan.common.error.CommonErrorCode;
import com.qinuan.gateway.auth.RedisGovernanceException;
import com.qinuan.gateway.config.GatewaySecurityProperties;
import com.qinuan.gateway.constant.GatewayConstants;
import com.qinuan.gateway.error.GatewayErrorCode;
import com.qinuan.gateway.support.GatewayResponseWriter;
import com.qinuan.gateway.support.IpAccessControlService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * IP 黑白名单过滤器（技术方案 8.5.5 / 11.3.3 / 11.3.4）。
 *
 * <p>白名单内直接放行且跳过后续限流前的黑名单判定逻辑由 {@link IpAccessControlService} 统一封装；
 * 黑名单命中返回 GW-407。Redis 动态名单读取失败时服务内部已降级为仅静态名单，
 * 只有显式抛出 {@link RedisGovernanceException} 才走 fail-open/fail-closed 决策。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IpAccessControlGlobalFilter implements GlobalFilter, Ordered {

    private final IpAccessControlService ipAccessControlService;
    private final GatewaySecurityProperties properties;
    private final GatewayResponseWriter responseWriter;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String clientIp = exchange.getAttribute(GatewayConstants.EXCHANGE_CLIENT_IP);
        return ipAccessControlService.isAllowed(clientIp)
                .flatMap(allowed -> Boolean.TRUE.equals(allowed)
                        ? chain.filter(exchange)
                        : responseWriter.writeError(exchange, GatewayErrorCode.IP_BLOCKED))
                .onErrorResume(RedisGovernanceException.class, ex ->
                        handleRedisFailure(exchange, chain, ex));
    }

    private Mono<Void> handleRedisFailure(ServerWebExchange exchange, GatewayFilterChain chain,
                                          RedisGovernanceException ex) {
        if (properties.isFailOpenOnRedisError()) {
            log.warn("IP 名单治理依赖故障，fail-open 放行 path={}", exchange.getRequest().getPath().value(), ex);
            return chain.filter(exchange);
        }
        log.error("IP 名单治理依赖故障，fail-closed 拒绝 path={}", exchange.getRequest().getPath().value(), ex);
        return responseWriter.writeError(exchange, GatewayErrorCode.GOVERNANCE_DEPENDENCY_DOWN,
                CommonErrorCode.DEPENDENCY_ERROR.getMessage());
    }

    @Override
    public int getOrder() {
        // 紧随 requestId 过滤器，在鉴权/限流前先做来源封禁
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }
}
