package com.qinuan.common.config;

import com.qinuan.common.web.GlobalExceptionHandler;
import com.qinuan.common.web.RequestIdFilter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;

/**
 * qinuan-common Web 基线自动装配。
 *
 * <p>业务服务引入 {@code qinuan-common} 后即自动获得：
 * <ul>
 *   <li>{@link RequestIdFilter}：requestId 生成/透传/MDC/响应头；</li>
 *   <li>{@link GlobalExceptionHandler}：统一异常与错误码映射；</li>
 *   <li>{@link JacksonConfig}：统一时间格式与容错策略。</li>
 * </ul>
 *
 * <p>仅在 Servlet Web 环境生效；业务方可自定义同名 Bean 覆盖默认实现。
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class QinuanWebAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(name = "requestIdFilter")
    public FilterRegistrationBean<RequestIdFilter> requestIdFilterRegistration() {
        FilterRegistrationBean<RequestIdFilter> registration = new FilterRegistrationBean<>(new RequestIdFilter());
        registration.setName("requestIdFilter");
        registration.addUrlPatterns("/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }

    @Bean
    @ConditionalOnMissingBean
    public GlobalExceptionHandler globalExceptionHandler() {
        return new GlobalExceptionHandler();
    }

    @Bean
    @ConditionalOnMissingBean
    public JacksonConfig jacksonConfig() {
        return new JacksonConfig();
    }
}
