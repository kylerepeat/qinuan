package com.qinuan.gateway.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 网关接入治理参数（技术方案 6.5 / 8.5 / 11.3）。
 *
 * <p>全部支持通过 Spring Cloud Config 下发并配合 {@code @RefreshScope} 热更新，
 * 路由规则本身走 {@code spring.cloud.gateway.routes}，由 Gateway 的 RefreshRoutesEvent 刷新。
 * 敏感项（Redis 密码、JWT 密钥）走环境变量，不在本类固化。
 */
@Data
@ConfigurationProperties(prefix = "qinuan.gateway.security")
public class GatewaySecurityProperties {

    /**
     * 鉴权白名单（技术方案 6.5.1 / 8.1.3）：登录、验证码、健康检查、开放回调直接放行，
     * 不做 JWT/会话校验，但仍经过 IP 风控与限流过滤器。
     * 支持 Ant 风格路径（/api/app/v1/auth/**）与精确路径。
     */
    private List<String> whitelist = new ArrayList<>();

    /** 静态 IP 黑名单（CIDR/单 IP），命中直接 403；可被 Redis 动态名单补充。 */
    private List<String> ipBlacklist = new ArrayList<>();

    /** 静态 IP 白名单（CIDR/单 IP）；非空时仅名单内 IP 允许通过，名单外默认拒绝。 */
    private List<String> ipWhitelist = new ArrayList<>();

    /** 是否合并 Redis 动态 IP 名单（运维可写 Redis 热封禁，无需重启网关）。 */
    private boolean redisIpListEnabled = true;

    /** 时间戳与防重放配置（技术方案 8.5.3）。 */
    private Replay replay = new Replay();

    /** 全局限流默认值，路由可通过 metadata 覆盖（技术方案 11.3.2）。 */
    private RateLimit rateLimit = new RateLimit();

    /** Redis 会话与黑名单配置（技术方案 6.5.3 / 7.8.2）。 */
    private Session session = new Session();

    /**
     * 治理依赖（Redis）故障时的容错开关：
     * true=放行（fail-open，本地开发默认，避免 Redis 抖动阻断全部流量）；
     * false=拒绝（fail-closed，生产建议，安全校验不被绕过）。
     */
    private boolean failOpenOnRedisError = true;

    /**
     * 时间戳/防重放治理。
     */
    @Data
    public static class Replay {

        /** 全局是否启用时间戳 + nonce 校验；关闭后仅 metadata.replay-protected=true 的路由强制校验。 */
        private boolean enabled = false;

        /** 请求时间戳允许的偏移窗口（毫秒），超出即拒绝。 */
        private long timestampWindowMillis = 5 * 60 * 1000L;

        /** nonce 在 Redis 中的占位 TTL（秒），一般与时间戳窗口对齐。 */
        private long nonceTtlSeconds = 300;
    }

    /**
     * 限流默认参数（Redis 令牌桶，spring-cloud-gateway RequestRateLimiter 语义）。
     */
    @Data
    public static class RateLimit {

        /** 是否启用全局限流过滤器；关闭后路由 metadata 中的限流配置也不生效。 */
        private boolean enabled = true;

        /** 默认令牌填充速率（请求/秒）。 */
        private int defaultReplenishRate = 100;

        /** 默认突发容量。 */
        private int defaultBurstCapacity = 200;
    }

    /**
     * Redis 会话与黑名单。
     */
    @Data
    public static class Session {

        /** 是否启用 Redis 会话存在性校验（关闭后仅做 JWT 本地校验，便于离线联调）。 */
        private boolean enabled = true;

        /** 是否启用 jti 黑名单校验。 */
        private boolean blacklistEnabled = true;
    }
}
