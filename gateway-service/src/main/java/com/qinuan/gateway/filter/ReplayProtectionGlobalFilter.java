package com.qinuan.gateway.filter;

import com.qinuan.common.error.CommonErrorCode;
import com.qinuan.gateway.auth.AuthenticationContext;
import com.qinuan.gateway.auth.IdentityDomain;
import com.qinuan.gateway.auth.RedisGovernanceException;
import com.qinuan.gateway.auth.RedisSessionService;
import com.qinuan.gateway.config.GatewaySecurityProperties;
import com.qinuan.gateway.constant.GatewayConstants;
import com.qinuan.gateway.error.GatewayErrorCode;
import com.qinuan.gateway.support.GatewayResponseWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * 时间戳 + nonce 防重放过滤器（技术方案 8.5.3）。
 *
 * <p>启用条件（满足其一即校验）：
 * <ul>
 *   <li>全局开关 {@code qinuan.gateway.security.replay.enabled=true}；</li>
 *   <li>路由 metadata 标记 {@code replay-protected=true}（开放回调、高风险接口）。</li>
 * </ul>
 *
 * <p>校验规则：
 * <ol>
 *   <li>{@code X-Timestamp} 为毫秒时间戳，与服务端当前时间差值超过配置窗口 → GW-408；</li>
 *   <li>{@code X-Nonce} 必传，Redis {@code SET NX EX} 占位失败说明窗口内重复 → GW-409；</li>
 *   <li>白名单请求未携带安全头时不强制（登录等接口由限流单独保护），
 *       但携带了时间戳却非法时仍然拒绝，避免绕过。</li>
 * </ol>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReplayProtectionGlobalFilter implements GlobalFilter, Ordered {

    private final GatewaySecurityProperties properties;
    private final RedisSessionService redisSessionService;
    private final GatewayResponseWriter responseWriter;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!shouldProtect(exchange)) {
            return chain.filter(exchange);
        }

        ServerHttpRequest request = exchange.getRequest();
        String timestampHeader = request.getHeaders().getFirst(GatewayConstants.HEADER_TIMESTAMP);
        String nonce = request.getHeaders().getFirst(GatewayConstants.HEADER_NONCE);

        Long timestamp = parseTimestamp(timestampHeader);
        if (timestamp == null) {
            return responseWriter.writeError(exchange, GatewayErrorCode.TIMESTAMP_INVALID,
                    GatewayErrorCode.TIMESTAMP_INVALID.getMessage() + "：X-Timestamp 缺失或格式错误");
        }
        long window = properties.getReplay().getTimestampWindowMillis();
        if (Math.abs(System.currentTimeMillis() - timestamp) > window) {
            log.warn("请求时间戳超出窗口 path={} timestamp={}", request.getPath().value(), timestamp);
            return responseWriter.writeError(exchange, GatewayErrorCode.TIMESTAMP_INVALID);
        }
        if (!StringUtils.hasText(nonce)) {
            return responseWriter.writeError(exchange, GatewayErrorCode.NONCE_DUPLICATED,
                    "缺少防重放请求头 X-Nonce");
        }

        IdentityDomain domain = resolveDomain(exchange);
        return redisSessionService.occupyNonce(domain, nonce, properties.getReplay().getNonceTtlSeconds())
                .flatMap(occupied -> {
                    if (Boolean.FALSE.equals(occupied)) {
                        log.warn("重复请求被拦截 path={} nonce={}", request.getPath().value(), nonce);
                        return responseWriter.writeError(exchange, GatewayErrorCode.NONCE_DUPLICATED);
                    }
                    return chain.filter(exchange);
                })
                .onErrorResume(RedisGovernanceException.class, ex -> handleRedisFailure(exchange, chain, ex));
    }

    private boolean shouldProtect(ServerWebExchange exchange) {
        Route route = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        if (route != null) {
            Object routeFlag = route.getMetadata().get(GatewayConstants.META_REPLAY_PROTECTED);
            if (Boolean.parseBoolean(String.valueOf(routeFlag))) {
                return true;
            }
        }
        return properties.getReplay().isEnabled();
    }

    private IdentityDomain resolveDomain(ServerWebExchange exchange) {
        AuthenticationContext authContext = exchange.getAttribute(GatewayConstants.EXCHANGE_AUTH_CONTEXT);
        if (authContext != null) {
            return authContext.getDomain();
        }
        String path = exchange.getRequest().getPath().value();
        if (path.startsWith("/api/admin/")) {
            return IdentityDomain.ADMIN;
        }
        if (path.startsWith("/api/dealer/")) {
            return IdentityDomain.DEALER;
        }
        return IdentityDomain.APP;
    }

    private Long parseTimestamp(String header) {
        if (!StringUtils.hasText(header)) {
            return null;
        }
        try {
            return Long.parseLong(header.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private Mono<Void> handleRedisFailure(ServerWebExchange exchange, GatewayFilterChain chain,
                                          RedisGovernanceException ex) {
        if (properties.isFailOpenOnRedisError()) {
            log.warn("防重放治理依赖故障，fail-open 放行 path={}", exchange.getRequest().getPath().value(), ex);
            return chain.filter(exchange);
        }
        log.error("防重放治理依赖故障，fail-closed 拒绝 path={}", exchange.getRequest().getPath().value(), ex);
        return responseWriter.writeError(exchange, GatewayErrorCode.GOVERNANCE_DEPENDENCY_DOWN,
                CommonErrorCode.DEPENDENCY_ERROR.getMessage());
    }

    @Override
    public int getOrder() {
        // 鉴权之后执行：需要认证上下文确定 nonce 归属身份域
        return Ordered.HIGHEST_PRECEDENCE + 30;
    }
}
