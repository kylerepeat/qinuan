package com.qinuan.gateway.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link GatewayPathMatcher} 单元测试：白名单 Ant 模式匹配。
 */
class GatewayPathMatcherTest {

    private final GatewayPathMatcher matcher = new GatewayPathMatcher();

    @Test
    @DisplayName("Ant 风格白名单匹配：通配、精确、不命中")
    void shouldMatchAntPatterns() {
        List<String> whitelist = List.of(
                "/api/app/v1/auth/login",
                "/api/open/v1/**",
                "/actuator/health");

        assertThat(matcher.matchesAny("/api/app/v1/auth/login", whitelist)).isTrue();
        assertThat(matcher.matchesAny("/api/open/v1/payments/wechat/callback", whitelist)).isTrue();
        // AntPathMatcher 中 /** 可匹配零段，/api/open/v1 本身也命中白名单（合理语义）
        assertThat(matcher.matchesAny("/api/open/v1", whitelist)).isTrue();
        assertThat(matcher.matchesAny("/api/open/v2/callbacks/x", whitelist)).isFalse();
        assertThat(matcher.matchesAny("/api/app/v1/orders", whitelist)).isFalse();
        assertThat(matcher.matchesAny("/actuator/health", whitelist)).isTrue();
        assertThat(matcher.matchesAny("/actuator/info", whitelist)).isFalse();
    }

    @Test
    @DisplayName("空白入参安全返回 false")
    void shouldReturnFalseForBlankInput() {
        assertThat(matcher.matchesAny(null, List.of("/**"))).isFalse();
        assertThat(matcher.matchesAny("/path", null)).isFalse();
        assertThat(matcher.matchesAny("/path", List.of("  "))).isFalse();
    }
}
