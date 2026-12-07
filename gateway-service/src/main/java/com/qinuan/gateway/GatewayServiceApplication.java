package com.qinuan.gateway;

import com.qinuan.gateway.config.GatewaySecurityProperties;
import com.qinuan.gateway.config.JwtProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * 七暖统一接入网关启动类（技术方案 6.2.1 / 6.5）。
 *
 * <p>网关是全系统唯一外部入口，仅承担接入治理，边界约束：
 * <ul>
 *   <li>只做路由转发、JWT/会话鉴权、限流、IP 风控、时间戳与防重放、CORS、请求日志与链路透传；</li>
 *   <li>不写业务数据、不连 MySQL、不执行业务规则、不替代下游做资源权限判断；</li>
 *   <li>基于 Spring Cloud Gateway（WebFlux + Netty 响应式栈），禁止引入 Servlet/MVC 依赖。</li>
 * </ul>
 *
 * <p>四类入口按 URI 前缀隔离（技术方案 8.1.3）：
 * {@code /api/app/v1}（App）、{@code /api/admin/v1}（运营后台）、
 * {@code /api/dealer/v1}（分销商）、{@code /api/open/v1}（公开/第三方回调）。
 */
@EnableDiscoveryClient
@SpringBootApplication
@EnableConfigurationProperties(JwtProperties.class)
public class GatewayServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayServiceApplication.class, args);
    }
}
