package com.qinuan.gateway.support;

import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;

/**
 * 轻量 CIDR 匹配器：支持 IPv4 单 IP 与 CIDR 网段（如 10.0.0.0/8），
 * IPv6 与主机名按精确相等兜底，避免为网关引入额外重量级网络库。
 */
@Component
public class CidrMatcher {

    /**
     * 目标 IP 是否命中任一规则（单 IP 或 CIDR）。
     */
    public boolean matchesAny(String ip, List<String> rules) {
        if (rules == null || rules.isEmpty() || ip == null || ip.isBlank()) {
            return false;
        }
        for (String rule : rules) {
            if (rule != null && matches(ip, rule.trim())) {
                return true;
            }
        }
        return false;
    }

    private boolean matches(String ip, String rule) {
        if (rule.isBlank()) {
            return false;
        }
        int slashIndex = rule.indexOf('/');
        try {
            if (slashIndex < 0) {
                // 单 IP：归一化为字节数组比较，兼容 IPv4/IPv6 字面量
                return InetAddress.getByName(ip).equals(InetAddress.getByName(rule));
            }
            // CIDR：当前仅实现 IPv4 网段匹配，IPv6 CIDR 退化为前缀字符串比较
            String networkPart = rule.substring(0, slashIndex);
            int prefixLength = Integer.parseInt(rule.substring(slashIndex + 1));
            byte[] target = InetAddress.getByName(ip).getAddress();
            byte[] network = InetAddress.getByName(networkPart).getAddress();
            if (target.length != network.length || target.length != 4) {
                return ip.startsWith(networkPart);
            }
            return matchV4Prefix(target, network, prefixLength);
        } catch (UnknownHostException | NumberFormatException ex) {
            return false;
        }
    }

    private boolean matchV4Prefix(byte[] target, byte[] network, int prefixLength) {
        if (prefixLength < 0 || prefixLength > 32) {
            return false;
        }
        int fullBytes = prefixLength / 8;
        int remainder = prefixLength % 8;
        for (int i = 0; i < fullBytes; i++) {
            if (target[i] != network[i]) {
                return false;
            }
        }
        if (remainder == 0) {
            return true;
        }
        int mask = 0xFF << (8 - remainder);
        return (target[fullBytes] & mask) == (network[fullBytes] & mask);
    }
}
