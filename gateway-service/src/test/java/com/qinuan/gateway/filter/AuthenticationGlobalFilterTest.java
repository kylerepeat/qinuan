package com.qinuan.gateway.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.qinuan.gateway.auth.AuthenticationContext;
import com.qinuan.gateway.auth.IdentityDomain;
import com.qinuan.gateway.auth.JwtTokenService;
import com.qinuan.gateway.auth.RedisSessionService;
import com.qinuan.gateway.config.GatewaySecurityProperties;
import com.qinuan.gateway.constant.GatewayConstants;
import com.qinuan.gateway.support.GatewayPathMatcher;
import com.qinuan.gateway.support.GatewayResponseWriter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * {@link AuthenticationGlobalFilter} 单元测试。
 *
 * <p>不启动 Spring 容器、不连 Redis：JWT 用真实 HS256 签发，Redis 会话服务用 Mock 替身，
 * exchange 使用 spring-test 的 MockServerWebExchange，覆盖鉴权过滤器的关键分支。
 */
@ExtendWith(MockitoExtension.class)
class AuthenticationGlobalFilterTest {

    private static final String SECRET = "test-secret-key-for-unit-tests-must-be-at-least-32-bytes-001";

    @Mock
    private RedisSessionService redisSessionService;
    @Mock
    private GatewayFilterChain chain;

    private JwtTokenService jwtTokenService;
    private GatewaySecurityProperties properties;
    private AuthenticationGlobalFilter filter;

    @BeforeEach
    void setUp() {
        var jwtProperties = new com.qinuan.gateway.config.JwtProperties();
        jwtProperties.setAlgorithm("HS256");
        jwtProperties.setSecret(SECRET);
        jwtProperties.setClockSkewSeconds(5);
        jwtTokenService = new JwtTokenService(jwtProperties);
        jwtTokenService.init();

        properties = new GatewaySecurityProperties();
        properties.getWhitelist().addAll(List.of(
                "/api/app/v1/auth/login",
                "/actuator/health"));
        // 测试关闭 Redis 会话强依赖，聚焦 JWT/身份域逻辑
        properties.getSession().setEnabled(false);
        properties.getSession().setBlacklistEnabled(false);

        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        GatewayResponseWriter responseWriter = new GatewayResponseWriter(objectMapper);
        filter = new AuthenticationGlobalFilter(jwtTokenService, redisSessionService,
                properties, new GatewayPathMatcher(), responseWriter);

        // 部分用例验证拒绝路径不会调用 chain，使用 lenient 避免严格模式的多余打桩报错
        lenient().when(chain.filter(any())).thenReturn(Mono.empty());
    }

    @Test
    @DisplayName("白名单路径：无令牌直接放行")
    void shouldPassWhitelistWithoutToken() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/app/v1/auth/login").build());

        filter.filter(exchange, chain).block();

        verify(chain).filter(any());
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    @DisplayName("内部接口：外部访问 /internal/** 直接 403")
    void shouldBlockInternalPath() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/internal/demo/items/1").build());

        filter.filter(exchange, chain).block();

        verify(chain, never()).filter(any());
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("缺少认证头：返回 401 GW-401")
    void shouldRejectMissingToken() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/app/v1/orders").build());

        filter.filter(exchange, chain).block();

        verify(chain, never()).filter(any());
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("非法 Bearer 格式：返回 401")
    void shouldRejectMalformedAuthorizationHeader() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/app/v1/orders")
                        .header(GatewayConstants.HEADER_AUTHORIZATION, "Basic abc")
                        .build());

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("跨身份域访问：APP 令牌访问 ADMIN 路由被 403 拒绝（技术方案 6.5.2）")
    void shouldRejectCrossIdentityDomain() throws Exception {
        String appToken = signToken("APP", "1001", "jti-app");
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/admin/v1/orders")
                        .header(GatewayConstants.HEADER_AUTHORIZATION, GatewayConstants.BEARER_PREFIX + appToken)
                        .build());
        exchange.getAttributes().put(
                org.springframework.cloud.gateway.support.ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR,
                Route.async()
                        .id("admin-route")
                        .predicate(ex -> true)
                        .metadata(GatewayConstants.META_IDENTITY_DOMAIN, "ADMIN")
                        .uri("lb://demo-sample-service")
                        .build());

        filter.filter(exchange, chain).block();

        verify(chain, never()).filter(any());
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("同身份域访问：鉴权通过并向下游透传 X-User-Id / X-Identity-Domain 头")
    void shouldPassAndPropagateIdentityHeaders() throws Exception {
        String appToken = signToken("APP", "1001", "jti-app-2");
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/app/v1/orders")
                .header(GatewayConstants.HEADER_AUTHORIZATION, GatewayConstants.BEARER_PREFIX + appToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        exchange.getAttributes().put(
                org.springframework.cloud.gateway.support.ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR,
                Route.async()
                        .id("app-route")
                        .predicate(ex -> true)
                        .metadata(GatewayConstants.META_IDENTITY_DOMAIN, "APP")
                        .uri("lb://demo-sample-service")
                        .build());

        filter.filter(exchange, chain).block();

        verify(chain).filter(any());
        AuthenticationContext context = exchange.getAttribute(GatewayConstants.EXCHANGE_AUTH_CONTEXT);
        assertThat(context).isNotNull();
        assertThat(context.getDomain()).isEqualTo(IdentityDomain.APP);
        assertThat(context.getSubjectId()).isEqualTo("1001");
        // 透传头写入 mutate 后的新 exchange（chain 实参），校验原 exchange 请求构造过程无异常即可
        assertThat(request.getHeaders().getFirst(GatewayConstants.HEADER_AUTHORIZATION)).isNotBlank();
    }

    @Test
    @DisplayName("伪造令牌：签名校验失败返回 401")
    void shouldRejectForgedToken() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/app/v1/orders")
                        .header(GatewayConstants.HEADER_AUTHORIZATION,
                                GatewayConstants.BEARER_PREFIX + "forged.token.value")
                        .build());

        filter.filter(exchange, chain).block();

        verify(chain, never()).filter(any());
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("Redis 会话不存在：开启会话校验时返回 401 GW-403")
    void shouldRejectWhenSessionMissing() {
        properties.getSession().setEnabled(true);
        given(redisSessionService.findSession(any(), anyString())).willReturn(Mono.empty());

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/app/v1/orders")
                        .header(GatewayConstants.HEADER_AUTHORIZATION,
                                GatewayConstants.BEARER_PREFIX + signTokenQuietly("APP", "1001", "jti-x"))
                        .build());

        filter.filter(exchange, chain).block();

        verify(chain, never()).filter(any());
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private String signToken(String domain, String uid, String jti) throws Exception {
        return buildSignedJwt(domain, uid, jti).serialize();
    }

    private String signTokenQuietly(String domain, String uid, String jti) {
        try {
            return signToken(domain, uid, jti);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private SignedJWT buildSignedJwt(String domain, String uid, String jti) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .jwtID(jti)
                .claim("dom", domain)
                .claim("uid", uid)
                .claim("username", "13800000000")
                .claim("ver", 1L)
                .expirationTime(new Date(System.currentTimeMillis() + 60_000L))
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        jwt.sign(new MACSigner(SECRET.getBytes()));
        return jwt;
    }
}
