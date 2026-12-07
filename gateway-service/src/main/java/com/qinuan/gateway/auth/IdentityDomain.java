package com.qinuan.gateway.auth;

/**
 * 身份域枚举（技术方案 6.5.2）：App 用户、运营后台、分销商后台三套身份域互相隔离，
 * 跨身份域访问由鉴权过滤器直接拒绝。
 */
public enum IdentityDomain {

    /** App 终端用户，入口前缀 /api/app/v1。 */
    APP,

    /** 平台运营管理员，入口前缀 /api/admin/v1。 */
    ADMIN,

    /** 分销商，入口前缀 /api/dealer/v1。 */
    DEALER;

    /**
     * 安全解析字符串身份域；非法值返回 null，由调用方按令牌无效处理。
     */
    public static IdentityDomain of(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        try {
            return IdentityDomain.valueOf(code.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
