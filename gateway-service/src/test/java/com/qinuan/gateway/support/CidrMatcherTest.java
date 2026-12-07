package com.qinuan.gateway.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link CidrMatcher} 单元测试：单 IP、CIDR 网段、非法规则兜底。
 */
class CidrMatcherTest {

    private final CidrMatcher matcher = new CidrMatcher();

    @Test
    @DisplayName("单 IP 精确命中")
    void shouldMatchSingleIp() {
        assertThat(matcher.matchesAny("192.168.1.10", List.of("192.168.1.10"))).isTrue();
        assertThat(matcher.matchesAny("192.168.1.11", List.of("192.168.1.10"))).isFalse();
    }

    @Test
    @DisplayName("CIDR 网段命中与边界")
    void shouldMatchCidrRange() {
        List<String> rules = List.of("10.0.0.0/8", "172.16.5.0/24");

        assertThat(matcher.matchesAny("10.255.255.255", rules)).isTrue();
        assertThat(matcher.matchesAny("10.0.0.1", rules)).isTrue();
        assertThat(matcher.matchesAny("172.16.5.120", rules)).isTrue();
        assertThat(matcher.matchesAny("172.16.6.1", rules)).isFalse();
        assertThat(matcher.matchesAny("192.168.1.1", rules)).isFalse();
    }

    @Test
    @DisplayName("空名单与非法规则安全返回 false")
    void shouldReturnFalseForEmptyOrInvalidRules() {
        assertThat(matcher.matchesAny("10.0.0.1", List.of())).isFalse();
        assertThat(matcher.matchesAny("10.0.0.1", List.of("not-an-ip", "10.0.0.0/99"))).isFalse();
        assertThat(matcher.matchesAny(null, List.of("10.0.0.0/8"))).isFalse();
    }
}
