package com.qinuan.gateway.support;

import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.util.StringUtils;

import java.net.InetSocketAddress;

/**
 * 客户端真实 IP 解析（技术方案 11.3.2：限流/风控按 IP 维度）。
 *
 * <p>优先级：{@code X-Forwarded-For} 首个非 unknown 地址 → {@code X-Real-IP} → 连接对端地址。
 * 网关处于反向代理之后，XFF 由可信代理追加；多跳 XFF 取最左（最初客户端）。
 */
public final class ClientIpResolver {

    private static final String UNKNOWN = "unknown";
    private static final String HEADER_X_FORWARDED_FOR = "X-Forwarded-For";
    private static final String HEADER_X_REAL_IP = "X-Real-IP";

    private ClientIpResolver() {
    }

    public static String resolve(ServerHttpRequest request) {
        String forwardedFor = request.getHeaders().getFirst(HEADER_X_FORWARDED_FOR);
        if (StringUtils.hasText(forwardedFor)) {
            for (String item : forwardedFor.split(",")) {
                String candidate = item.trim();
                if (!candidate.isBlank() && !UNKNOWN.equalsIgnoreCase(candidate)) {
                    return stripZoneAndPort(candidate);
                }
            }
        }

        String realIp = request.getHeaders().getFirst(HEADER_X_REAL_IP);
        if (StringUtils.hasText(realIp) && !UNKNOWN.equalsIgnoreCase(realIp)) {
            return stripZoneAndPort(realIp.trim());
        }

        InetSocketAddress remoteAddress = request.getRemoteAddress();
        if (remoteAddress != null && remoteAddress.getAddress() != null) {
            return remoteAddress.getAddress().getHostAddress();
        }
        return "";
    }

    /**
     * 去掉 IPv6 区域标识（%eth0）与可能携带的端口，统一为可用于名单匹配的地址。
     */
    private static String stripZoneAndPort(String ip) {
        String result = ip;
        int zoneIndex = result.indexOf('%');
        if (zoneIndex >= 0) {
            result = result.substring(0, zoneIndex);
        }
        // IPv4 字面量带端口的兜底处理
        if (!result.startsWith("[") && result.contains(":") && result.split(":").length == 2) {
            result = result.substring(0, result.indexOf(':'));
        }
        return result;
    }
}
