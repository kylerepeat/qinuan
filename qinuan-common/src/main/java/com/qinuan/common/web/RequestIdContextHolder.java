package com.qinuan.common.web;

import org.slf4j.MDC;

import java.util.UUID;

/**
 * requestId 上下文持有器。
 *
 * <p>基于 SLF4J MDC 实现：{@code RequestIdFilter} 在请求入口写入，
 * 业务代码与日志 pattern 通过 {@code %X{requestId}} 取用，请求结束时清理。
 * 统一响应 {@code R} 也从这里取 requestId，保证响应体、响应头、日志三处一致。
 *
 * <p>对应技术方案 8.5.6 / 12.5.4：通过 requestId 贯穿网关、服务、日志与第三方调用。
 */
public final class RequestIdContextHolder {

    /** MDC key，logback pattern 中以 %X{requestId} 引用。 */
    public static final String MDC_KEY = "requestId";

    /** 标准请求头名（技术方案 8.5.4 的 X-Request-Id 追踪标识）。 */
    public static final String HEADER_NAME = "X-Request-Id";

    private RequestIdContextHolder() {
    }

    /**
     * 生成 32 位无横线十六进制 requestId，与文档示例风格保持一致。
     */
    public static String generateRequestId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * 写入当前线程 requestId。
     */
    public static void setRequestId(String requestId) {
        MDC.put(MDC_KEY, requestId);
    }

    /**
     * 读取当前线程 requestId；不存在时返回 null。
     */
    public static String getRequestId() {
        return MDC.get(MDC_KEY);
    }

    /**
     * 请求结束清理，避免线程池复用导致的串号。
     */
    public static void clear() {
        MDC.remove(MDC_KEY);
    }
}
