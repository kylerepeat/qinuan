package com.qinuan.common.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;

import java.time.ZoneId;
import java.util.TimeZone;

/**
 * Jackson 序列化基线。
 *
 * <p>统一时间为 ISO 8601（技术方案 8.1.5 第 2 条），时区默认 Asia/Shanghai；
 * 反序列化忽略未知字段，保证服务端加字段后老客户端不报错（向后兼容，8.1.6）。
 */
public class JacksonConfig {

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer qinuanJacksonCustomizer() {
        return builder -> builder
                .modulesToInstall(new JavaTimeModule())
                .timeZone(TimeZone.getTimeZone(ZoneId.of("Asia/Shanghai")))
                .featuresToDisable(
                        // 不用时间戳数字，输出 ISO 8601 字符串
                        com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS,
                        // 忽略请求中的未知字段，提升接口向后兼容性
                        DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }

    /**
     * 暴露给需要直接使用 ObjectMapper 的场景（如第三方报文解析），保持与 MVC 一致的配置。
     */
    @Bean
    public ObjectMapper qinuanObjectMapper(Jackson2ObjectMapperBuilderCustomizer customizer) {
        org.springframework.http.converter.json.Jackson2ObjectMapperBuilder builder =
                new org.springframework.http.converter.json.Jackson2ObjectMapperBuilder();
        customizer.customize(builder);
        return builder.build();
    }
}
