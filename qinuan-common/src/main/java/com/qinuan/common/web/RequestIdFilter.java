package com.qinuan.common.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * requestId 入口过滤器。
 *
 * <p>处理规则：
 * <ol>
 *   <li>优先透传上游（网关/调用方）传入的 {@code X-Request-Id}，保证全链路同一标识；</li>
 *   <li>缺失时在服务入口生成新的 32 位 requestId；</li>
 *   <li>写入 MDC 供日志使用，并回写到响应头，方便前端/联调定位；</li>
 *   <li>请求结束（含异常）后清理 MDC，防止线程复用串号。</li>
 * </ol>
 *
 * <p>最高优先级，确保后续异常处理器也能拿到 requestId。
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String requestId = request.getHeader(RequestIdContextHolder.HEADER_NAME);
        if (requestId == null || requestId.isBlank()) {
            requestId = RequestIdContextHolder.generateRequestId();
        } else {
            requestId = requestId.trim();
        }

        RequestIdContextHolder.setRequestId(requestId);
        response.setHeader(RequestIdContextHolder.HEADER_NAME, requestId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            RequestIdContextHolder.clear();
        }
    }
}
