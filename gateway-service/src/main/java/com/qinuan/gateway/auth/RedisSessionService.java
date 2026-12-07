package com.qinuan.gateway.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinuan.gateway.config.GatewaySecurityProperties;
import com.qinuan.gateway.constant.GatewayConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Redis 会话、黑名单查询服务（技术方案 6.5.3 / 7.8.2）。
 *
 * <p>网关对 Redis 只读不写会话数据：登录、登出、踢下线由认证服务维护。
 * Key 规范：
 * <ul>
 *   <li>{@code session:{domain}:{subjectId}} -> 会话 JSON；</li>
 *   <li>{@code auth:blacklist:{jti}} -> 存在即代表令牌已吊销。</li>
 * </ul>
 *
 * <p>所有 Redis 访问的异常向上游以 {@link RedisGovernanceException} 显式传播，
 * 由过滤器按 {@code failOpenOnRedisError} 策略统一决策，避免错误被静默吞掉。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RedisSessionService {

    private final ReactiveStringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final GatewaySecurityProperties properties;

    /**
     * 查询登录会话；Key 不存在返回 empty Mono。
     */
    public Mono<LoginSession> findSession(IdentityDomain domain, String subjectId) {
        String key = GatewayConstants.REDIS_KEY_SESSION + domain.name() + ":" + subjectId;
        return redisTemplate.opsForValue().get(key)
                .flatMap(json -> Mono.fromCallable(() -> objectMapper.readValue(json, LoginSession.class)))
                .onErrorMap(ex -> !(ex instanceof RedisGovernanceException),
                        ex -> new RedisGovernanceException("读取登录会话失败 key=" + key, ex));
    }

    /**
     * 令牌是否在黑名单中。
     */
    public Mono<Boolean> isBlacklisted(String jti) {
        if (!properties.getSession().isBlacklistEnabled() || jti == null || jti.isBlank()) {
            return Mono.just(false);
        }
        String key = GatewayConstants.REDIS_KEY_BLACKLIST + jti;
        return redisTemplate.hasKey(key)
                .onErrorMap(ex -> new RedisGovernanceException("查询令牌黑名单失败 key=" + key, ex));
    }

    /**
     * 占位防重放 nonce：SET NX EX 成功返回 true；key 已存在（重复请求）返回 false。
     */
    public Mono<Boolean> occupyNonce(IdentityDomain domain, String nonce, long ttlSeconds) {
        String key = GatewayConstants.REDIS_KEY_NONCE + domain.name() + ":" + nonce;
        return redisTemplate.opsForValue().setIfAbsent(key, "1", java.time.Duration.ofSeconds(ttlSeconds))
                .onErrorMap(ex -> new RedisGovernanceException("写入防重放 nonce 失败 key=" + key, ex));
    }
}
