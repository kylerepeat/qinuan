package com.qinuan.gateway.support;

import com.qinuan.gateway.config.GatewaySecurityProperties;
import com.qinuan.gateway.constant.GatewayConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;

/**
 * IP 黑白名单判定（技术方案 8.5.5 / 11.3.3）。
 *
 * <p>两层来源合并：
 * <ol>
 *   <li>静态名单：配置中心下发的 {@code qinuan.gateway.security.ip-*}，随配置刷新热更新；</li>
 *   <li>动态名单：Redis Set（{@code security:ip:blacklist} / {@code security:ip:whitelist}），
 *       运维直接 SADD/SREM 即可热封禁/解封，无需重启或发版。</li>
 * </ol>
 *
 * <p>判定顺序：黑名单命中 → 拒绝；白名单非空且未命中 → 拒绝；其余放行。
 * Redis 异常向上传播为 {@link com.qinuan.gateway.auth.RedisGovernanceException}，容错策略由过滤器统一决策。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IpAccessControlService {

    private final GatewaySecurityProperties properties;
    private final ReactiveStringRedisTemplate redisTemplate;
    private final CidrMatcher cidrMatcher;

    /**
     * @return true=允许通过；false=命中黑名单或不在启用的白名单内
     */
    public Mono<Boolean> isAllowed(String clientIp) {
        if (clientIp == null || clientIp.isBlank()) {
            return Mono.just(true);
        }
        return loadRedisList(GatewayConstants.REDIS_KEY_IP_BLACKLIST)
                .map(redisBlacklist -> {
                    List<String> blacklist = new ArrayList<>(properties.getIpBlacklist());
                    blacklist.addAll(redisBlacklist);
                    return blacklist;
                })
                .flatMap(blacklist -> {
                    if (cidrMatcher.matchesAny(clientIp, blacklist)) {
                        log.warn("IP 命中黑名单被拒绝 ip={}", clientIp);
                        return Mono.just(false);
                    }
                    return loadRedisList(GatewayConstants.REDIS_KEY_IP_WHITELIST).map(redisWhitelist -> {
                        List<String> whitelist = new ArrayList<>(properties.getIpWhitelist());
                        whitelist.addAll(redisWhitelist);
                        if (whitelist.isEmpty()) {
                            return true;
                        }
                        boolean allowed = cidrMatcher.matchesAny(clientIp, whitelist);
                        if (!allowed) {
                            log.warn("IP 未命中白名单被拒绝 ip={}", clientIp);
                        }
                        return allowed;
                    });
                });
    }

    private Mono<List<String>> loadRedisList(String key) {
        if (!properties.isRedisIpListEnabled()) {
            return Mono.just(List.of());
        }
        return redisTemplate.opsForSet().members(key)
                .collectList()
                .onErrorResume(ex -> {
                    log.warn("读取 Redis 动态 IP 名单失败 key={}，本次仅使用静态名单", key, ex);
                    return Mono.just(List.of());
                });
    }
}
