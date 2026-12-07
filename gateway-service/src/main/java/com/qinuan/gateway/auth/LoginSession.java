package com.qinuan.gateway.auth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 登录会话快照，存储在 Redis（{@code session:{domain}:{subjectId}}，技术方案 7.8.2）。
 *
 * <p>由认证服务（auth-user-service）在登录成功时写入，网关只读不写：
 * <ul>
 *   <li>登出/踢下线时认证服务删除 Key 或写入黑名单，网关随即拒绝该令牌；</li>
 *   <li>{@code tokenVersion} 与 JWT 中的 ver claim 比对，不一致视为会话已刷新，旧令牌失效；</li>
 *   <li>网关不持久化任何会话数据，Redis 故障按配置的 fail-open/fail-closed 策略处理。</li>
 * </ul>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginSession implements Serializable {

    /** 登录主体 ID（App 用户 ID / 管理员 ID / 分销商 ID）。 */
    private String subjectId;

    /** 身份域：APP / ADMIN / DEALER。 */
    private String domain;

    /** 登录账号（手机号/账号名），用于透传与日志，敏感信息不得入内。 */
    private String username;

    /** 会话内当前令牌版本，与 JWT ver claim 比对。 */
    private Long tokenVersion;

    /** 本次登录签发的 JWT 唯一 ID，用于与黑名单联动。 */
    private String jti;

    /** 会话创建时间（毫秒）。 */
    private Long createdAt;

    /** 会话过期时间（毫秒）。 */
    private Long expiresAt;
}
