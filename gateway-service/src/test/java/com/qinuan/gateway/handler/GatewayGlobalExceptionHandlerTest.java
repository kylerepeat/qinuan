package com.qinuan.gateway.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.qinuan.gateway.constant.GatewayConstants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.support.NotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import java.net.ConnectException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link GatewayGlobalExceptionHandler} 单元测试：下游不可达类异常统一映射为 503 GW-503。
 */
class GatewayGlobalExceptionHandlerTest {

    private GatewayGlobalExceptionHandler handler;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        handler = new GatewayGlobalExceptionHandler(new com.qinuan.gateway.support.GatewayResponseWriter(objectMapper));
    }

    @Test
    @DisplayName("Gateway NotFoundException（无可用实例）映射为 503")
    void shouldMapNotFoundExceptionTo503() {
        MockServerWebExchange exchange = newExchange();
        handler.handle(exchange, new NotFoundException("lb://demo-sample-service 无可用实例")).block();
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    @DisplayName("连接拒绝异常（沿包装因果链）识别并映射为 503")
    void shouldMapConnectExceptionTo503() {
        MockServerWebExchange exchange = newExchange();
        // 模拟 Netty：连接异常被外层包装，处理器需沿 cause 链识别
        ConnectException cause = new ConnectException("Connection refused");
        RuntimeException wrapped = new RuntimeException("annotated connect failure", cause);

        handler.handle(exchange, wrapped).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    @DisplayName("未预期异常兜底为 500 SYS-500")
    void shouldMapUnexpectedExceptionTo500() {
        MockServerWebExchange exchange = newExchange();
        handler.handle(exchange, new IllegalStateException("boom")).block();
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    private MockServerWebExchange newExchange() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/app/v1/demo/items").build());
        exchange.getAttributes().put(GatewayConstants.HEADER_REQUEST_ID, "req-handler-test");
        return exchange;
    }
}
