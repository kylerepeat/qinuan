package com.qinuan.demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * 脚手架示例服务启动类。
 *
 * <p>作为后续业务服务（auth-user-service / order-service 等）的模板，演示：
 * <ul>
 *   <li>通过 {@code spring.config.import} 从 Config Server 拉取配置；</li>
 *   <li>注册到 Consul 并暴露健康检查；</li>
 *   <li>按 DDD 分层（interfaces / application / domain / infrastructure）组织代码；</li>
 *   <li>统一响应、分页、业务异常、参数校验、未捕获异常五类接口写法。</li>
 * </ul>
 */
@EnableDiscoveryClient
@SpringBootApplication
@ConfigurationPropertiesScan
public class DemoSampleServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(DemoSampleServiceApplication.class, args);
    }
}
