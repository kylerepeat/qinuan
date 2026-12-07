package com.qinuan.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsWebFilter;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;
import org.springframework.web.util.pattern.PathPatternParser;

import java.util.List;

/**
 * 网关统一 CORS 处理（技术方案 6.5.1 第 4 条）。
 *
 * <p>CORS 在网关统一收口，下游服务不再重复配置跨域，避免双重 CORS 头互相覆盖。
 * 允许来源通过配置中心下发（{@code qinuan.gateway.cors.allowed-origins}），
 * 默认仅放行本地开发源；生产必须收敛为明确的 App/后台域名，禁止 "*" 配合 credentials。
 * Bean 定义见 {@link GatewayRefreshConfig}，支持 refresh 热更新。
 */
@Configuration
public class CorsConfig {

    @Bean
    public CorsWebFilter corsWebFilter(CorsProperties corsProperties) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(corsProperties.getAllowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setExposedHeaders(List.of("X-Request-Id", "X-Client-Ip"));
        config.setAllowCredentials(true);
        config.setMaxAge(corsProperties.getMaxAgeSeconds());

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource(new PathPatternParser());
        source.registerCorsConfiguration("/**", config);
        return new CorsWebFilter(source);
    }
}
