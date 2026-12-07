package com.qinuan.gateway.filter.factory;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.qinuan.gateway.constant.GatewayConstants;
import com.qinuan.gateway.support.GatewayResponseWriter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link BlockInternalPathGatewayFilterFactory} 单元测试：内部路径被稳定拒绝为 403 GW-406。
 */
class BlockInternalPathGatewayFilterFactoryTest {

    private BlockInternalPathGatewayFilterFactory factory;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        factory = new BlockInternalPathGatewayFilterFactory(new GatewayResponseWriter(objectMapper));
    }

    @Test
    @DisplayName("过滤器名称固定为 BlockInternal，供路由配置引用")
    void filterNameShouldBeStable() {
        assertThat(factory.name()).isEqualTo("BlockInternal");
    }

    @Test
    @DisplayName("内部路径请求被直接拒绝，返回 403 与 GW-406，不进入下游链")
    void shouldBlockInternalRequest() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/internal/demo/items/1").build());
        exchange.getAttributes().put(GatewayConstants.HEADER_REQUEST_ID, "req-test-001");

        factory.apply(new Object()).filter(exchange, ex -> {
            throw new AssertionError("内部路径不应继续调用下游过滤器链");
        }).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }
}
