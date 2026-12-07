package com.qinuan.gateway.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 网关 CORS 参数。
 */
@Data
@ConfigurationProperties(prefix = "qinuan.gateway.cors")
public class CorsProperties {

    /**
     * 允许来源模式列表。默认仅本地开发端口；生产由 Config Server 下发明确域名。
     * 使用 OriginPattern 而非 allowedOrigins，以便在 allowCredentials=true 时仍可精确匹配。
     */
    private List<String> allowedOrigins = new ArrayList<>(List.of(
            "http://localhost:*",
            "http://127.0.0.1:*"));

    /** 预检请求缓存时间（秒）。 */
    private long maxAgeSeconds = 1800L;
}
