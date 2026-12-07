package com.qinuan.gateway;

import com.qinuan.common.config.QinuanWebAutoConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 网关 Spring 上下文冒烟测试。
 *
 * <p>验证两个关键约束：
 * <ol>
 *   <li>应用以 REACTIVE Web 应用类型启动（WebFlux + Netty），不是 SERVLET；</li>
 *   <li>qinuan-common 的 {@link QinuanWebAutoConfiguration} 因 SERVLET 条件守卫不会生效，
 *       不会注册任何 Servlet Filter / @RestControllerAdvice，WebFlux 隔离成立。</li>
 * </ol>
 *
 * <p>测试配置关闭 Consul/Config/Redis 强依赖，离线即可运行。
 */
@SpringBootTest
class GatewayApplicationContextTest {

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    @DisplayName("上下文启动且 Web 应用类型为 REACTIVE")
    void contextShouldStartAsReactiveApplication() {
        assertThat(applicationContext).isNotNull();
        // 响应式网关环境存在 WebFlux 的核心组件，且不依赖 Servlet DispatcherServlet
        assertThat(applicationContext.containsBean("webHandler")).isTrue();
        assertThat(applicationContext.containsBean("dispatcherServlet")).isFalse();
    }

    @Test
    @DisplayName("qinuan-common 的 Servlet 自动装配在网关中休眠，不注册 requestIdFilter/globalExceptionHandler")
    void servletAutoConfigurationShouldBeDormant() {
        // 网关自己的响应式 Jackson 配置应当生效
        assertThat(applicationContext.containsBean("gatewayJacksonConfig")).isTrue();
        // common 中的 Servlet 专属 Bean 名不应存在
        assertThat(applicationContext.containsBean("requestIdFilter")).isFalse();
        assertThat(applicationContext.containsBean("globalExceptionHandler")).isFalse();
        // 网关自己的响应式全局异常处理器应当生效
        assertThat(applicationContext.containsBean("gatewayGlobalExceptionHandler")).isTrue();
    }

    @Test
    @DisplayName("核心治理过滤器全部注册到响应式过滤链")
    void governanceFiltersShouldBeRegistered() {
        String[] expectedBeans = {
                "requestIdGlobalFilter",
                "ipAccessControlGlobalFilter",
                "authenticationGlobalFilter",
                "replayProtectionGlobalFilter",
                "rateLimitGlobalFilter"
        };
        for (String beanName : expectedBeans) {
            assertThat(applicationContext.containsBean(beanName))
                    .as("治理过滤器 %s 应已注册", beanName)
                    .isTrue();
        }
    }
}
