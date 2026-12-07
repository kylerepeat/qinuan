package com.qinuan.gateway.config;

import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 治理参数热刷新配置（技术方案 4.4.2 / 6.4.2）。
 *
 * <p>配置中心更新白名单、IP 名单、限流默认值、防重放窗口等参数后，
 * 调用网关 {@code POST /actuator/refresh} 即重建这两个配置 Bean，无需重启。
 * 路由规则（spring.cloud.gateway.routes）由 Gateway 监听 RefreshRoutesEvent 自行刷新。
 */
@Configuration
public class GatewayRefreshConfig {

    @Bean
    @RefreshScope
    public GatewaySecurityProperties gatewaySecurityProperties() {
        return new GatewaySecurityProperties();
    }

    @Bean
    @RefreshScope
    public CorsProperties corsProperties() {
        return new CorsProperties();
    }
}
