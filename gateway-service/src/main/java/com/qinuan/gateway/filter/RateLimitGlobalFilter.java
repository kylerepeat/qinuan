package com.qinuan.gateway.filter;

import com.qinuan.gateway.auth.AuthenticationContext;
import com.qinuan.gateway.auth.RedisGovernanceException;
import com.qinuan.gateway.config.GatewaySecurityProperties;
import com.qinuan.gateway.constant.GatewayConstants;
import com.qinuan.gateway.error.GatewayErrorCode;
import com.qinuan.gateway.ratelimit.RateLimitDimension;
import com.qinuan.gateway.ratelimit.RedisRateLimitService;
import com.qinuan.gateway.support.GatewayResponseWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * 网关限流全局过滤器（技术方案 8.5.5 / 11.3.2）。
 *
 * <p>参数来源（优先级从高到低）：
 * <ol>
 *   <li>路由 metadata：{@code rate-limit-key}（IP/USER/GLOBAL）、
 *       {@code rate-limit-replenish-rate}、{@code rate-limit-burst-capacity}；</li>
 *   <li>全局默认：{@code qinuan.gateway.security.rate-limit.*}。</li>
 * </ol>
 *
 * <p>未配置限流维度的路由不做限流；Redis 故障按 fail-open/fail-closed 统一策略处理。
 * 拒绝时返回 HTTP 429 + GW-429，响应体保持统一 R 结构。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimitGlobalFilter implements GlobalFilter, Ordered {

    private static final String GLOBAL_DIMENSION_ID = "GLOBAL";

    private final RedisRateLimitService rateLimitService;
    private final GatewaySecurityProperties properties;
    private final GatewayResponseWriter responseWriter;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!properties.getRateLimit().isEnabled()) {
            return chain.filter(exchange);
        }

        Route route = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        if (route == null) {
            return chain.filter(exchange);
        }
        Map<String, Object> metadata = route.getMetadata();
        RateLimitDimension dimension = resolveDimension(metadata);
        if (dimension == null) {
            return chain.filter(exchange);
        }

        int replenishRate = resolveInt(metadata, GatewayConstants.META_RATE_LIMIT_REPLENISH,
                properties.getRateLimit().getDefaultReplenishRate());
        int burstCapacity = resolveInt(metadata, GatewayConstants.META_RATE_LIMIT_BURST,
                properties.getRateLimit().getDefaultBurstCapacity());
        String dimensionId = resolveDimensionId(exchange, dimension);

        return rateLimitService
                .tryAcquire(dimension, dimensionId, route.getId(), replenishRate, burstCapacity)
                .flatMap(allowed -> {
                    if (Boolean.TRUE.equals(allowed)) {
                        return chain.filter(exchange);
                    }
                    log.warn("触发限流 route={} dimension={} id={}", route.getId(), dimension, dimensionId);
                    return responseWriter.writeError(exchange, GatewayErrorCode.RATE_LIMITED);
                })
                .onErrorResume(RedisGovernanceException.class, ex -> handleRedisFailure(exchange, chain, ex));
    }

    private RateLimitDimension resolveDimension(Map<String, Object> metadata) {
        Object raw = metadata.get(GatewayConstants.META_RATE_LIMIT_KEY);
        if (raw == null || !StringUtils.hasText(raw.toString())) {
            return null;
        }
        try {
            return RateLimitDimension.valueOf(raw.toString().trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            log.warn("路由限流维度配置非法 value={}，本路由跳过限流", raw);
            return null;
        }
    }

    private String resolveDimensionId(ServerWebExchange exchange, RateLimitDimension dimension) {
        return switch (dimension) {
            case IP -> {
                String clientIp = exchange.getAttribute(GatewayConstants.EXCHANGE_CLIENT_IP);
                yield StringUtils.hasText(clientIp) ? clientIp : "unknown-ip";
            }
            case USER -> {
                AuthenticationContext authContext = exchange.getAttribute(GatewayConstants.EXCHANGE_AUTH_CONTEXT);
                yield authContext != null ? authContext.getDomain().name() + ":" + authContext.getSubjectId()
                        : "anonymous";
            }
            case GLOBAL -> GLOBAL_DIMENSION_ID;
        };
    }

    private int resolveInt(Map<String, Object> metadata, String key, int defaultValue) {
        Object raw = metadata.get(key);
        if (raw == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(raw.toString().trim());
        } catch (NumberFormatException ex) {
            log.warn("路由限流参数非法 key={} value={}，回退默认值 {}", key, raw, defaultValue);
            return defaultValue;
        }
    }

    private Mono<Void> handleRedisFailure(ServerWebExchange exchange, GatewayFilterChain chain,
                                          RedisGovernanceException ex) {
        if (properties.isFailOpenOnRedisError()) {
            log.warn("限流治理依赖故障，fail-open 放行 path={}", exchange.getRequest().getPath().value(), ex);
            return chain.filter(exchange);
        }
        log.error("限流治理依赖故障，fail-closed 拒绝 path={}", exchange.getRequest().getPath().value(), ex);
        return responseWriter.writeError(exchange, GatewayErrorCode.GOVERNANCE_DEPENDENCY_DOWN);
    }

    @Override
    public int getOrder() {
        // 鉴权与防重放之后、Netty 路由转发之前
        return Ordered.HIGHEST_PRECEDENCE + 40;
    }
}
