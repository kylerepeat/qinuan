package com.qinuan.gateway.filter;

import com.nimbusds.jwt.JWTClaimsSet;
import com.qinuan.common.error.CommonErrorCode;
import com.qinuan.gateway.auth.AuthenticationContext;
import com.qinuan.gateway.auth.IdentityDomain;
import com.qinuan.gateway.auth.JwtTokenService;
import com.qinuan.gateway.auth.JwtVerificationException;
import com.qinuan.gateway.auth.LoginSession;
import com.qinuan.gateway.auth.RedisGovernanceException;
import com.qinuan.gateway.auth.RedisSessionService;
import com.qinuan.gateway.config.GatewaySecurityProperties;
import com.qinuan.gateway.constant.GatewayConstants;
import com.qinuan.gateway.error.GatewayErrorCode;
import com.qinuan.gateway.support.GatewayPathMatcher;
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
 * 统一鉴权全局过滤器（技术方案 6.5.2 / 6.5.3 / 11.1）。
 *
 * <p>处理顺序：
 * <ol>
 *   <li>内部接口 {@code /internal/**} 一律不对外开放，直接 403；</li>
 *   <li>白名单（登录/验证码/健康检查/开放回调）跳过令牌校验直接放行；</li>
 *   <li>解析 Bearer JWT：签名、过期、身份域 claim 本地校验；</li>
 *   <li>Redis 黑名单（jti）+ 会话存在性 + 令牌版本校验，支持登出失效与踢下线；</li>
 *   <li>路由 metadata 声明的身份域与 JWT 身份域必须一致，跨身份域直接 403；</li>
 *   <li>通过后把身份信息以 X-* 头透传给下游，下游只做资源权限复核。</li>
 * </ol>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthenticationGlobalFilter implements GlobalFilter, Ordered {

    /** 内部服务接口前缀（技术方案 8.1.3），网关外部不可达。 */
    private static final String INTERNAL_PREFIX = "/internal/";

    private final JwtTokenService jwtTokenService;
    private final RedisSessionService redisSessionService;
    private final GatewaySecurityProperties properties;
    private final GatewayPathMatcher pathMatcher;
    private final GatewayResponseWriter responseWriter;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getPath().value();

        // 1. 内部接口封锁：任何外部入口都不允许访问 /internal/**
        if (path.startsWith(INTERNAL_PREFIX)) {
            log.warn("内部接口外部访问被拒绝 path={}", path);
            return responseWriter.writeError(exchange, GatewayErrorCode.INTERNAL_PATH_BLOCKED);
        }

        // 2. 白名单放行（登录、验证码、健康检查、开放回调），仍经过 IP 风控与限流
        if (pathMatcher.matchesAny(path, properties.getWhitelist())) {
            return chain.filter(exchange);
        }

        // 3. 提取 Bearer 令牌
        String authorization = request.getHeaders().getFirst(GatewayConstants.HEADER_AUTHORIZATION);
        if (!StringUtils.hasText(authorization) || !authorization.startsWith(GatewayConstants.BEARER_PREFIX)) {
            return responseWriter.writeError(exchange, GatewayErrorCode.TOKEN_MISSING);
        }
        String token = authorization.substring(GatewayConstants.BEARER_PREFIX.length()).trim();
        if (token.isBlank()) {
            return responseWriter.writeError(exchange, GatewayErrorCode.TOKEN_MISSING);
        }

        // 4. JWT 本地校验（纯 CPU，无 IO）
        JWTClaimsSet claims;
        try {
            claims = jwtTokenService.verifyAndParse(token);
        } catch (JwtVerificationException ex) {
            log.warn("JWT 校验失败 path={} reason={}", path, ex.getMessage());
            return responseWriter.writeError(exchange, GatewayErrorCode.TOKEN_INVALID);
        }

        final AuthenticationContext authContext;
        try {
            authContext = jwtTokenService.toAuthenticationContext(claims);
        } catch (JwtVerificationException ex) {
            log.warn("JWT claim 转换失败 path={} reason={}", path, ex.getMessage());
            return responseWriter.writeError(exchange, GatewayErrorCode.TOKEN_INVALID);
        }

        // 5. Redis 黑名单 + 会话校验
        return validateSession(exchange, chain, authContext);
    }

    private Mono<Void> validateSession(ServerWebExchange exchange, GatewayFilterChain chain,
                                       AuthenticationContext authContext) {
        Mono<Boolean> blacklistCheck = properties.getSession().isBlacklistEnabled()
                ? redisSessionService.isBlacklisted(authContext.getJti())
                : Mono.just(false);

        return blacklistCheck.flatMap(blacklisted -> {
            if (Boolean.TRUE.equals(blacklisted)) {
                log.warn("令牌命中黑名单 jti={} domain={}", authContext.getJti(), authContext.getDomain());
                return responseWriter.writeError(exchange, GatewayErrorCode.TOKEN_BLACKLISTED);
            }
            if (!properties.getSession().isEnabled()) {
                // 会话校验关闭（离线联调）：仅 JWT 本地校验通过即放行
                return continueWithIdentityCheck(exchange, chain, authContext, null);
            }
            return redisSessionService.findSession(authContext.getDomain(), authContext.getSubjectId())
                    .flatMap(session -> continueWithIdentityCheck(exchange, chain, authContext, session))
                    .switchIfEmpty(Mono.defer(() -> {
                        log.warn("登录会话不存在或已登出 domain={} subjectId={}",
                                authContext.getDomain(), authContext.getSubjectId());
                        return responseWriter.writeError(exchange, GatewayErrorCode.SESSION_NOT_FOUND);
                    }));
        }).onErrorResume(RedisGovernanceException.class, ex -> handleRedisFailure(exchange, chain, ex));
    }

    private Mono<Void> continueWithIdentityCheck(ServerWebExchange exchange, GatewayFilterChain chain,
                                                 AuthenticationContext authContext, LoginSession session) {
        // 令牌版本一致性：会话版本与 JWT ver 不一致说明旧令牌已被刷新/踢下线
        if (session != null && session.getTokenVersion() != null && authContext.getTokenVersion() != null
                && !session.getTokenVersion().equals(authContext.getTokenVersion())) {
            log.warn("令牌版本与会话不一致 subjectId={} jwtVer={} sessionVer={}",
                    authContext.getSubjectId(), authContext.getTokenVersion(), session.getTokenVersion());
            return responseWriter.writeError(exchange, GatewayErrorCode.TOKEN_INVALID);
        }

        // 6. 身份域与路由入口匹配校验（跨身份域直接拒绝，技术方案 6.5.2）
        // 路由匹配信息由 RouteToRequestUrlFilter 之前的路由谓词阶段写入 exchange
        Route matchedRoute = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        String expectedDomain = matchedRoute == null ? null
                : matchedRoute.getMetadata().getOrDefault(GatewayConstants.META_IDENTITY_DOMAIN, "").toString();
        if (!StringUtils.hasText(expectedDomain)) {
            expectedDomain = resolveDomainByPath(exchange.getRequest().getPath().value());
        }
        if (StringUtils.hasText(expectedDomain)) {
            IdentityDomain expected = IdentityDomain.of(expectedDomain);
            if (expected != null && expected != authContext.getDomain()) {
                log.warn("跨身份域访问被拒绝 expected={} actual={} path={}",
                        expected, authContext.getDomain(), exchange.getRequest().getPath().value());
                return responseWriter.writeError(exchange, GatewayErrorCode.IDENTITY_DOMAIN_MISMATCH);
            }
        }

        // 7. 透传身份头给下游，并剥离客户端伪造的同名头，防止越权伪造
        exchange.getAttributes().put(GatewayConstants.EXCHANGE_AUTH_CONTEXT, authContext);
        ServerHttpRequest mutated = exchange.getRequest().mutate()
                .headers(headers -> {
                    headers.remove(GatewayConstants.HEADER_IDENTITY_DOMAIN);
                    headers.remove(GatewayConstants.HEADER_USER_ID);
                    headers.remove(GatewayConstants.HEADER_USERNAME);
                    headers.remove(GatewayConstants.HEADER_TOKEN_VERSION);
                    headers.add(GatewayConstants.HEADER_IDENTITY_DOMAIN, authContext.getDomain().name());
                    headers.add(GatewayConstants.HEADER_USER_ID, authContext.getSubjectId());
                    if (StringUtils.hasText(authContext.getUsername())) {
                        headers.add(GatewayConstants.HEADER_USERNAME, authContext.getUsername());
                    }
                    if (authContext.getTokenVersion() != null) {
                        headers.add(GatewayConstants.HEADER_TOKEN_VERSION, String.valueOf(authContext.getTokenVersion()));
                    }
                })
                .build();
        return chain.filter(exchange.mutate().request(mutated).build());
    }

    /**
     * 路由未显式声明 metadata.identity-domain 时，按四类入口前缀推断期望身份域；
     * /api/open 与无法识别的前缀返回 null（不做域约束，由白名单/下游兜底）。
     */
    private String resolveDomainByPath(String path) {
        if (path.startsWith("/api/app/")) {
            return GatewayConstants.DOMAIN_APP;
        }
        if (path.startsWith("/api/admin/")) {
            return GatewayConstants.DOMAIN_ADMIN;
        }
        if (path.startsWith("/api/dealer/")) {
            return GatewayConstants.DOMAIN_DEALER;
        }
        return null;
    }

    private Mono<Void> handleRedisFailure(ServerWebExchange exchange, GatewayFilterChain chain,
                                          RedisGovernanceException ex) {
        if (properties.isFailOpenOnRedisError()) {
            log.warn("鉴权治理依赖故障，fail-open 放行 path={}", exchange.getRequest().getPath().value(), ex);
            return chain.filter(exchange);
        }
        log.error("鉴权治理依赖故障，fail-closed 拒绝 path={}", exchange.getRequest().getPath().value(), ex);
        return responseWriter.writeError(exchange, GatewayErrorCode.GOVERNANCE_DEPENDENCY_DOWN,
                CommonErrorCode.DEPENDENCY_ERROR.getMessage());
    }

    @Override
    public int getOrder() {
        // IP 风控之后、限流之前完成身份识别，让限流可以按登录主体维度计数
        return Ordered.HIGHEST_PRECEDENCE + 20;
    }
}
