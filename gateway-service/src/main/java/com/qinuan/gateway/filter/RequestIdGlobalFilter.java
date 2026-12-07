package com.qinuan.gateway.filter;

import com.qinuan.gateway.constant.GatewayConstants;
import com.qinuan.gateway.support.ClientIpResolver;
import com.qinuan.common.web.RequestIdContextHolder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * 网关 requestId 入口过滤器（技术方案 8.5.6 / 12.5.4）。
 *
 * <p>规则与 qinuan-common 的 Servlet 版 RequestIdFilter 对齐：
 * 优先透传客户端 {@code X-Request-Id}，缺失则生成 32 位十六进制 ID；
 * 写入 exchange 属性供后续过滤器与响应写出器使用，并回写响应头、向下游透传。
 *
 * <p>响应式链路线程会切换，不依赖 ThreadLocal/MDC 跨线程传递；
 * MDC 仅在当前订阅线程内写入用于本过滤器日志，请求结束即清理。
 */
@Slf4j
@Component
public class RequestIdGlobalFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String requestId = request.getHeaders().getFirst(GatewayConstants.HEADER_REQUEST_ID);
        if (requestId == null || requestId.isBlank()) {
            requestId = RequestIdContextHolder.generateRequestId();
        } else {
            requestId = requestId.trim();
        }

        exchange.getAttributes().put(GatewayConstants.HEADER_REQUEST_ID, requestId);
        RequestIdContextHolder.setRequestId(requestId);

        String clientIp = ClientIpResolver.resolve(request);
        exchange.getAttributes().put(GatewayConstants.EXCHANGE_CLIENT_IP, clientIp);

        ServerHttpRequest mutatedRequest = request.mutate()
                .header(GatewayConstants.HEADER_REQUEST_ID, requestId)
                .header(GatewayConstants.HEADER_CLIENT_IP, clientIp)
                .build();
        ServerWebExchange mutatedExchange = exchange.mutate().request(mutatedRequest).build();
        mutatedExchange.getResponse().getHeaders().add(GatewayConstants.HEADER_REQUEST_ID, requestId);

        log.info("网关接收请求 method={} path={} clientIp={}", request.getMethod(), request.getPath().value(), clientIp);

        return chain.filter(mutatedExchange)
                .doFinally(signal -> RequestIdContextHolder.clear());
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
