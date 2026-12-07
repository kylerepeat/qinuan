package com.qinuan.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.config.server.EnableConfigServer;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * 七暖统一配置中心启动类。
 *
 * <p>基于 Spring Cloud Config（技术方案 4.4.2）：
 * <ul>
 *   <li>本地开发默认 native 后端，直接读取仓库内 config-repo 目录；</li>
 *   <li>测试/生产通过环境变量切换 Git 后端，配置变更走版本库评审与回滚；</li>
 *   <li>同时注册到 Consul，业务服务通过服务名 {@code qinuan-config-server} 发现本服务。</li>
 * </ul>
 *
 * <p>Consul 只承担服务发现，不承担配置中心职责（不使用 Consul KV）。
 */
@EnableConfigServer
@EnableDiscoveryClient
@SpringBootApplication
public class QinuanConfigServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(QinuanConfigServerApplication.class, args);
    }
}
