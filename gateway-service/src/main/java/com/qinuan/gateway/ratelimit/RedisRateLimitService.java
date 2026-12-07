package com.qinuan.gateway.ratelimit;

import com.qinuan.gateway.auth.RedisGovernanceException;
import com.qinuan.gateway.constant.GatewayConstants;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 基于 Redis Lua 令牌桶的响应式限流器（技术方案 11.3.2）。
 *
 * <p>脚本在 Redis 单线程内原子完成令牌补充与扣减，网关多实例共享同一计数，
 * 实现全局限流语义。桶空闲超过 TTL 自动回收，避免 Key 无限膨胀。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RedisRateLimitService {

    /** 空闲桶回收时间：取限流窗口的较大值，保证突发流量期间桶状态连续。 */
    private static final long BUCKET_TTL_SECONDS = 600L;

    private final ReactiveStringRedisTemplate redisTemplate;

    private RedisScript<List> rateLimitScript;

    @PostConstruct
    @SuppressWarnings("unchecked")
    void init() {
        try {
            ClassPathResource resource = new ClassPathResource("scripts/rate_limiter.lua");
            String scriptText = resource.getContentAsString(StandardCharsets.UTF_8);
            this.rateLimitScript = RedisScript.of(scriptText, List.class);
            log.info("网关限流 Lua 脚本加载完成");
        } catch (Exception ex) {
            throw new IllegalStateException("加载限流脚本 rate_limiter.lua 失败", ex);
        }
    }

    /**
     * 尝试获取一个令牌。
     *
     * @param dimension     限流维度
     * @param dimensionId   维度标识（IP / 用户 ID / 固定 GLOBAL）
     * @param routeId       路由 ID，与维度共同构成隔离的桶
     * @param replenishRate 令牌填充速率（个/秒）
     * @param burstCapacity 桶容量（突发上限）
     * @return true=放行；false=已被限流
     */
    public Mono<Boolean> tryAcquire(RateLimitDimension dimension, String dimensionId, String routeId,
                                    int replenishRate, int burstCapacity) {
        String key = GatewayConstants.REDIS_KEY_RATE_LIMIT + routeId + ":"
                + dimension.name() + ":" + dimensionId;
        List<String> keys = List.of(key);
        List<String> args = List.of(
                String.valueOf(burstCapacity),
                String.valueOf(replenishRate),
                String.valueOf(System.currentTimeMillis()),
                "1",
                String.valueOf(BUCKET_TTL_SECONDS));

        return redisTemplate.execute(rateLimitScript, keys, args)
                .next()
                .map(result -> {
                    List<?> list = (List<?>) result;
                    Long allowed = ((Number) list.get(0)).longValue();
                    Long remaining = ((Number) list.get(1)).longValue();
                    log.debug("限流判定 key={} allowed={} remaining={}", key, allowed, remaining);
                    return allowed == 1L;
                })
                .onErrorMap(ex -> new RedisGovernanceException("Redis 限流判定失败 key=" + key, ex));
    }
}
