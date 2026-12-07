package com.qinuan.gateway.auth;

/**
 * JWT 校验异常：解析失败、签名错误、过期、claim 缺失等令牌本身的问题统一抛本异常，
 * 由鉴权过滤器映射为 GW-402（令牌无效）。
 */
public class JwtVerificationException extends RuntimeException {

    public JwtVerificationException(String message) {
        super(message);
    }

    public JwtVerificationException(String message, Throwable cause) {
        super(message, cause);
    }
}
