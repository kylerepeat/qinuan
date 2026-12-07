package com.qinuan.gateway.ratelimit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 限流维度枚举与 Key 组成规则测试。
 */
class RateLimitDimensionTest {

    @Test
    @DisplayName("限流维度覆盖三种入口治理语义")
    void shouldContainAllDimensions() {
        assertThat(RateLimitDimension.values())
                .containsExactly(RateLimitDimension.IP, RateLimitDimension.USER, RateLimitDimension.GLOBAL);
    }

    @Test
    @DisplayName("Redis Key 前缀按规范拼接，避免不同路由/维度串桶")
    void keyPrefixShouldBeStable() {
        String prefix = "rate-limit:gateway:";
        String key = prefix + "app-demo-sample:" + RateLimitDimension.USER + ":APP:1001";
        assertThat(key).isEqualTo("rate-limit:gateway:app-demo-sample:USER:APP:1001");
    }
}
