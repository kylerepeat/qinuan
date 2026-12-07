package com.qinuan.demo.infrastructure.config;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * 示例服务业务配置项，绑定配置中心下发的 {@code qinuan.demo.*}。
 *
 * <p>演示“配置驱动”（技术方案 3.2 第 4 条）：业务参数放配置中心而非写死，
 * 后续运营配置类规则照此模式下沉到 Config Server。
 */
@Data
@Validated
@ConfigurationProperties(prefix = "qinuan.demo")
public class DemoProperties {

    /** 功能开关示例。 */
    private boolean featureEnabled = true;

    /** 分页上限示例。 */
    private int maxPageSize = 100;

    /** 欢迎语，验证 dev profile 配置覆盖。 */
    @NotBlank
    private String welcomeMessage = "欢迎使用七暖脚手架示例服务";
}
