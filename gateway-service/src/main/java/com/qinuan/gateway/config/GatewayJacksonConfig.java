package com.qinuan.gateway.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.ZoneId;
import java.util.TimeZone;

/**
 * 网关响应式 Jackson 基线。
 *
 * <p>qinuan-common 的 {@code JacksonConfig} 由 Servlet 条件自动装配，在 WebFlux 网关上休眠，
 * 因此这里提供等价的响应式环境定制：ISO 8601 时间、Asia/Shanghai、忽略未知字段，
 * 保证网关错误响应与下游服务的序列化口径一致（技术方案 8.1.5）。
 */
@Configuration
public class GatewayJacksonConfig {

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer gatewayJacksonCustomizer() {
        return builder -> builder
                .modulesToInstall(new JavaTimeModule())
                .timeZone(TimeZone.getTimeZone(ZoneId.of("Asia/Shanghai")))
                .featuresToDisable(
                        com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS,
                        DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }
}
