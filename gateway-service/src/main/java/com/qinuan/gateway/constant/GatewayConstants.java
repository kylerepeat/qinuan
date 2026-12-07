package com.qinuan.gateway.constant;

/**
 * 网关侧统一常量：透传请求头、Redis Key 前缀、路由元数据键、身份域编码。
 *
 * <p>命名与技术方案 7.8.4 的缓存 Key 规范（模块前缀:业务:标识）和
 * 8.5.4 的请求头约定（X-Request-Id / X-Idempotency-Key）保持一致。
 */
public final class GatewayConstants {

    private GatewayConstants() {
    }

    /* ===================== 透传请求头（网关 -> 下游服务） ===================== */

    /** 链路追踪 ID（技术方案 8.5.4），由网关生成或透传，全链路同一标识。 */
    public static final String HEADER_REQUEST_ID = "X-Request-Id";

    /** 认证方案标准头。 */
    public static final String HEADER_AUTHORIZATION = "Authorization";

    /** Bearer Token 前缀。 */
    public static final String BEARER_PREFIX = "Bearer ";

    /** 身份域透传头：APP / ADMIN / DEALER，下游服务据此区分访问主体。 */
    public static final String HEADER_IDENTITY_DOMAIN = "X-Identity-Domain";

    /** 登录主体 ID 透传头（App 用户 ID / 管理员 ID / 分销商 ID）。 */
    public static final String HEADER_USER_ID = "X-User-Id";

    /** 登录主体账号透传头（手机号/账号名），仅透传非敏感展示字段。 */
    public static final String HEADER_USERNAME = "X-Username";

    /** 令牌版本号透传头，供下游做会话一致性复核。 */
    public static final String HEADER_TOKEN_VERSION = "X-Token-Version";

    /** 客户端真实 IP 透传头。 */
    public static final String HEADER_CLIENT_IP = "X-Client-Ip";

    /* ===================== 客户端安全请求头（时间戳/防重放，技术方案 8.5.3） ===================== */

    /** 请求时间戳头：毫秒级 Unix 时间。 */
    public static final String HEADER_TIMESTAMP = "X-Timestamp";

    /** 请求随机串/唯一请求号头：配合时间戳做 Redis 防重放。 */
    public static final String HEADER_NONCE = "X-Nonce";

    /* ===================== 身份域编码（技术方案 6.5.2 三套身份域） ===================== */

    /** App 用户身份域。 */
    public static final String DOMAIN_APP = "APP";

    /** 运营后台身份域。 */
    public static final String DOMAIN_ADMIN = "ADMIN";

    /** 分销商后台身份域。 */
    public static final String DOMAIN_DEALER = "DEALER";

    /* ===================== Redis Key 前缀（技术方案 7.8.4） ===================== */

    /** 登录会话：session:{domain}:{subjectId} -> 会话 JSON。 */
    public static final String REDIS_KEY_SESSION = "session:";

    /** 登出/令牌黑名单：auth:blacklist:{jti}，存在即拒绝。 */
    public static final String REDIS_KEY_BLACKLIST = "auth:blacklist:";

    /** 防重放随机数：security:nonce:{domain}:{nonce}，SET NX EX 占位。 */
    public static final String REDIS_KEY_NONCE = "security:nonce:";

    /** 动态 IP 黑名单（运维可直接写 Redis 热更新）：security:ip:blacklist（Set）。 */
    public static final String REDIS_KEY_IP_BLACKLIST = "security:ip:blacklist";

    /** 动态 IP 白名单（运维可直接写 Redis 热更新）：security:ip:whitelist（Set）。 */
    public static final String REDIS_KEY_IP_WHITELIST = "security:ip:whitelist";

    /** 网关限流 Key 前缀，KeyResolver 与 RedisRateLimiter 共用。 */
    public static final String REDIS_KEY_RATE_LIMIT = "rate-limit:gateway:";

    /* ===================== 路由元数据键（spring.cloud.gateway.routes[].metadata） ===================== */

    /** 路由期望的身份域；鉴权过滤器据此校验 JWT 身份域与入口是否匹配，跨域直接拒绝。 */
    public static final String META_IDENTITY_DOMAIN = "identity-domain";

    /** 路由是否强制时间戳 + nonce 防重放校验（开放回调/高风险接口置 true）。 */
    public static final String META_REPLAY_PROTECTED = "replay-protected";

    /** 路由级限流维度：IP / USER / GLOBAL。 */
    public static final String META_RATE_LIMIT_KEY = "rate-limit-key";

    /** 路由级限流：令牌桶填充速率（请求/秒）。 */
    public static final String META_RATE_LIMIT_REPLENISH = "rate-limit-replenish-rate";

    /** 路由级限流：令牌桶突发容量。 */
    public static final String META_RATE_LIMIT_BURST = "rate-limit-burst-capacity";

    /* ===================== 交换属性键（过滤器间传值） ===================== */

    /** 解析后的认证上下文在 exchange 中的属性键。 */
    public static final String EXCHANGE_AUTH_CONTEXT = "qinuanAuthContext";

    /** 客户端 IP 在 exchange 中的属性键。 */
    public static final String EXCHANGE_CLIENT_IP = "qinuanClientIp";
}
