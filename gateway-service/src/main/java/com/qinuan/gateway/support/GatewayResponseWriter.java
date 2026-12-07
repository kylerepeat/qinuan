package com.qinuan.gateway.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinuan.common.error.ErrorCode;
import com.qinuan.gateway.constant.GatewayConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 网关统一错误响应写出器。
 *
 * <p>响应体结构对齐技术方案 8.1.5 与 qinuan-common 的 {@code R}：
 * {@code code/message/requestId/data/timestamp}。
 * 因为响应式线程上没有 qinuan-common 依赖的 MDC 上下文，这里直接从 exchange 属性取
 * requestId（由 RequestIdFilter 写入），不依赖 ThreadLocal。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GatewayResponseWriter {

    private final ObjectMapper objectMapper;

    /**
     * 按错误码自带的 HTTP 状态写出统一错误响应。
     */
    public Mono<Void> writeError(ServerWebExchange exchange, ErrorCode errorCode) {
        return writeError(exchange, errorCode, errorCode.getMessage());
    }

    /**
     * 按错误码 + 自定义提示写出统一错误响应。
     */
    public Mono<Void> writeError(ServerWebExchange exchange, ErrorCode errorCode, String message) {
        Object requestIdAttr = exchange.getAttributes().get(GatewayConstants.HEADER_REQUEST_ID);
        String requestId = requestIdAttr == null ? null : requestIdAttr.toString();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", errorCode.getCode());
        body.put("message", message);
        body.put("requestId", requestId);
        body.put("data", null);
        body.put("timestamp", OffsetDateTime.now());

        exchange.getResponse().setStatusCode(HttpStatus.valueOf(errorCode.getHttpStatus()));
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        // 用 set 覆盖而非 add：RequestIdGlobalFilter 已写过同名响应头，避免重复
        if (requestId != null) {
            exchange.getResponse().getHeaders().set(GatewayConstants.HEADER_REQUEST_ID, requestId);
        }

        return Mono.fromCallable(() -> objectMapper.writeValueAsBytes(body))
                .flatMap(bytes -> exchange.getResponse()
                        .writeWith(Mono.just(exchange.getResponse().bufferFactory().wrap(bytes))))
                .onErrorResume(ex -> {
                    log.error("网关错误响应写出失败 code={}", errorCode.getCode(), ex);
                    // 序列化极端失败时退化为纯文本，保证客户端能收到状态码
                    byte[] fallback = ("{\"code\":\"SYS-500\",\"message\":\"网关响应写出失败\"}")
                            .getBytes(StandardCharsets.UTF_8);
                    return exchange.getResponse()
                            .writeWith(Mono.just(exchange.getResponse().bufferFactory().wrap(fallback)));
                });
    }
}
