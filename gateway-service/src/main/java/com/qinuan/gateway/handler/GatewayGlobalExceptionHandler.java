package com.qinuan.gateway.handler;

import com.qinuan.common.error.CommonErrorCode;
import com.qinuan.gateway.constant.GatewayConstants;
import com.qinuan.gateway.error.GatewayErrorCode;
import com.qinuan.gateway.support.GatewayResponseWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.cloud.gateway.support.NotFoundException;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.ConnectException;
import java.util.concurrent.TimeoutException;

/**
 * 网关全局异常处理器（响应式，技术方案 8.6.6）。
 *
 * <p>优先级高于 Gateway 默认的 {@code DefaultErrorWebExceptionHandler}，
 * 把过滤器链与路由转发阶段抛出的未捕获异常统一包装为 R 结构错误响应：
 * <ul>
 *   <li>下游无可用实例 / 连接失败（{@link NotFoundException}）→ GW-503；</li>
 *   <li>通用 ResponseStatusException → 按其 HTTP 状态映射，body 仍为统一结构；</li>
 *   <li>其余未预期异常 → SYS-500，日志保留堆栈，对外只返回通用提示。</li>
 * </ul>
 * 各过滤器内可预期的治理失败已在过滤器内直接写出，不进入本兜底。
 */
@Slf4j
@Order(-2)
@Component
@RequiredArgsConstructor
public class GatewayGlobalExceptionHandler implements ErrorWebExceptionHandler {

    private final GatewayResponseWriter responseWriter;

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        ServerHttpResponse response = exchange.getResponse();
        if (response.isCommitted()) {
            // 响应已提交（如下游开始返回后断连），只能结束交换，不能再写错误体
            log.error("响应已提交后发生异常 path={}", exchange.getRequest().getPath().value(), ex);
            return Mono.error(ex);
        }

        Object requestId = exchange.getAttributes().get(GatewayConstants.HEADER_REQUEST_ID);
        if (ex instanceof NotFoundException) {
            log.warn("下游服务不可用 path={} reason={}", exchange.getRequest().getPath().value(), ex.getMessage());
            return responseWriter.writeError(exchange, GatewayErrorCode.UPSTREAM_UNAVAILABLE);
        }
        // 下游连接拒绝/超时（Netty 会把 ConnectException 包进 AnnotatedConnectException，沿因果链识别）
        if (isCausedBy(ex, ConnectException.class) || isCausedBy(ex, TimeoutException.class)) {
            log.warn("下游连接失败或超时 path={} reason={}", exchange.getRequest().getPath().value(), ex.getMessage());
            return responseWriter.writeError(exchange, GatewayErrorCode.UPSTREAM_UNAVAILABLE);
        }
        if (ex instanceof ResponseStatusException rse) {
            HttpStatus status = HttpStatus.resolve(rse.getStatusCode().value());
            log.warn("网关响应状态异常 path={} status={} reason={}",
                    exchange.getRequest().getPath().value(), rse.getStatusCode().value(), rse.getReason());
            if (status != null && status == HttpStatus.TOO_MANY_REQUESTS) {
                return responseWriter.writeError(exchange, com.qinuan.gateway.error.GatewayErrorCode.RATE_LIMITED);
            }
            return responseWriter.writeError(exchange, CommonErrorCode.DEPENDENCY_ERROR,
                    rse.getReason() == null ? CommonErrorCode.DEPENDENCY_ERROR.getMessage() : rse.getReason());
        }

        log.error("网关未捕获异常 path={} requestId={}",
                exchange.getRequest().getPath().value(), requestId, ex);
        return responseWriter.writeError(exchange, CommonErrorCode.INTERNAL_ERROR);
    }

    /**
     * 沿异常因果链判断是否包含指定类型（Netty 的 AnnotatedConnectException 等包装异常需要解套）。
     */
    private boolean isCausedBy(Throwable ex, Class<? extends Throwable> targetType) {
        Throwable current = ex;
        while (current != null) {
            if (targetType.isInstance(current)) {
                return true;
            }
            if (current.getCause() == current) {
                return false;
            }
            current = current.getCause();
        }
        return false;
    }
}
