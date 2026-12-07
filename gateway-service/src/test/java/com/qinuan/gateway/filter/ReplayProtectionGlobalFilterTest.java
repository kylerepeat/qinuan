package com.qinuan.gateway.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.qinuan.gateway.auth.RedisGovernanceException;
import com.qinuan.gateway.auth.RedisSessionService;
import com.qinuan.gateway.config.GatewaySecurityProperties;
import com.qinuan.gateway.constant.GatewayConstants;
import com.qinuan.gateway.support.GatewayResponseWriter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * {@link ReplayProtectionGlobalFilter} 单元测试：时间戳窗口、nonce 重复、路由级开关。
 */
@ExtendWith(MockitoExtension.class)
class ReplayProtectionGlobalFilterTest {

    @Mock
    private RedisSessionService redisSessionService;
    @Mock
    private GatewayFilterChain chain;

    private GatewaySecurityProperties properties;
    private ReplayProtectionGlobalFilter filter;

    @BeforeEach
    void setUp() {
        properties = new GatewaySecurityProperties();
        properties.getReplay().setEnabled(false);
        properties.getReplay().setTimestampWindowMillis(300_000L);
        properties.getReplay().setNonceTtlSeconds(300L);
        properties.setFailOpenOnRedisError(false);

        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        filter = new ReplayProtectionGlobalFilter(properties, redisSessionService,
                new GatewayResponseWriter(objectMapper));
        // 拒绝类用例不会调用 chain，使用 lenient 避免严格模式多余打桩报错
        lenient().when(chain.filter(any())).thenReturn(Mono.empty());
    }

    private MockServerWebExchange exchangeWithRoute(boolean replayProtected, String timestamp, String nonce) {
        MockServerHttpRequest request = MockServerHttpRequest.post("/api/open/v1/payments/callback")
                .header(GatewayConstants.HEADER_TIMESTAMP, timestamp)
                .header(GatewayConstants.HEADER_NONCE, nonce)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        Route.AsyncBuilder builder = Route.async().id("open-route").predicate(ex -> true).uri("lb://demo");
        if (replayProtected) {
            builder.metadata(GatewayConstants.META_REPLAY_PROTECTED, "true");
        }
        exchange.getAttributes().put(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR, builder.build());
        return exchange;
    }

    @Test
    @DisplayName("未开启防护的路由：无安全头也直接放行")
    void shouldPassWhenProtectionDisabled() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/app/v1/orders").build());

        filter.filter(exchange, chain).block();

        verify(chain).filter(any());
        verify(redisSessionService, never()).occupyNonce(any(), anyString(), anyLong());
    }

    @Test
    @DisplayName("路由级防护开启 + 合法时间戳与新 nonce：占位成功后放行")
    void shouldPassWhenNonceOccupied() {
        given(redisSessionService.occupyNonce(any(), anyString(), anyLong())).willReturn(Mono.just(true));
        MockServerWebExchange exchange = exchangeWithRoute(true,
                String.valueOf(System.currentTimeMillis()), "nonce-001");

        filter.filter(exchange, chain).block();

        verify(chain).filter(any());
    }

    @Test
    @DisplayName("时间戳超出窗口：返回 400 GW-408")
    void shouldRejectOutOfWindowTimestamp() {
        MockServerWebExchange exchange = exchangeWithRoute(true,
                String.valueOf(System.currentTimeMillis() - 600_000L), "nonce-002");

        filter.filter(exchange, chain).block();

        verify(chain, never()).filter(any());
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("nonce 窗口内重复：占位失败返回 409 GW-409")
    void shouldRejectDuplicatedNonce() {
        given(redisSessionService.occupyNonce(any(), anyString(), anyLong())).willReturn(Mono.just(false));
        MockServerWebExchange exchange = exchangeWithRoute(true,
                String.valueOf(System.currentTimeMillis()), "nonce-dup");

        filter.filter(exchange, chain).block();

        verify(chain, never()).filter(any());
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("缺少时间戳头：返回 400")
    void shouldRejectMissingTimestamp() {
        MockServerWebExchange exchange = exchangeWithRoute(true, "", "nonce-003");

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Redis 故障且 fail-closed：返回 503 不放行")
    void shouldFailClosedWhenRedisDown() {
        given(redisSessionService.occupyNonce(any(), anyString(), anyLong()))
                .willReturn(Mono.error(new RedisGovernanceException("redis down", new RuntimeException())));
        MockServerWebExchange exchange = exchangeWithRoute(true,
                String.valueOf(System.currentTimeMillis()), "nonce-004");

        filter.filter(exchange, chain).block();

        verify(chain, never()).filter(any());
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }
}
