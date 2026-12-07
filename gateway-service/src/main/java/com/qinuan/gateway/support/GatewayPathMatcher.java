package com.qinuan.gateway.support;

import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;

import java.util.List;

/**
 * 网关路径匹配器：基于 Spring {@link AntPathMatcher} 支持白名单/黑名单的
 * Ant 风格模式（{@code /api/app/v1/auth/**}、精确路径、单段占位 {@code /x/*}）。
 *
 * <p>网关运行在 WebFlux 上，但 AntPathMatcher 是与容器无关的纯字符串工具，可安全使用。
 */
@Component
public class GatewayPathMatcher {

    private final AntPathMatcher matcher = new AntPathMatcher();

    /**
     * 请求路径是否命中任一模式。
     */
    public boolean matchesAny(String path, List<String> patterns) {
        if (patterns == null || patterns.isEmpty() || path == null) {
            return false;
        }
        for (String pattern : patterns) {
            if (pattern != null && !pattern.isBlank() && matcher.match(pattern.trim(), path)) {
                return true;
            }
        }
        return false;
    }
}
