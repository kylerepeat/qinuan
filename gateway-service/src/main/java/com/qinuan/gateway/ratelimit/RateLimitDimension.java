package com.qinuan.gateway.ratelimit;

/**
 * 限流维度（技术方案 11.3.2）。
 */
public enum RateLimitDimension {

    /** 按客户端 IP 限流：未登录入口、登录/验证码接口的主要维度。 */
    IP,

    /** 按登录主体 ID 限流：鉴权通过后的业务接口维度，防止单用户刷接口。 */
    USER,

    /** 全局限流：不区分来源，保护路由整体容量。 */
    GLOBAL
}
