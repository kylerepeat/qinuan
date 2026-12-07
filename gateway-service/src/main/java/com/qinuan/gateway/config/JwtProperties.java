package com.qinuan.gateway.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 校验参数（技术方案 6.5.3：JWT 作为访问令牌载体）。
 *
 * <p>密钥只允许通过环境变量注入，仓库内仅保留本地开发默认值（技术方案 13.4.3 密钥红线）。
 * 支持两种签名算法：
 * <ul>
 *   <li>HS256：对称密钥，本地/默认模式，{@code secret} 长度需 ≥ 32 字节；</li>
 *   <li>RS256：非对称公钥，生产推荐，{@code public-key-location} 指向 PEM 公钥文件。</li>
 * </ul>
 */
@Data
@ConfigurationProperties(prefix = "qinuan.gateway.jwt")
public class JwtProperties {

    /** 签名算法：HS256（默认）或 RS256。 */
    private String algorithm = "HS256";

    /** HS256 对称密钥；生产必须由 JWT_SECRET 环境变量覆盖，禁止使用默认值上线。 */
    private String secret = "qinuan-dev-jwt-secret-please-change-in-prod-0123456789";

    /** RS256 公钥 PEM 文件位置（classpath: 或 file: 前缀），RS256 模式必填。 */
    private String publicKeyLocation;

    /** 时钟偏移容忍秒数，缓解网关与签发方机器时钟差异。 */
    private long clockSkewSeconds = 60;

    /** JWT 中承载身份域的 claim 名（APP/ADMIN/DEALER）。 */
    private String domainClaim = "dom";

    /** JWT 中承载登录主体 ID 的 claim 名。 */
    private String subjectIdClaim = "uid";

    /** JWT 中承载登录主体账号的 claim 名。 */
    private String usernameClaim = "username";

    /** JWT 中承载令牌版本号的 claim 名，与 Redis 会话版本比对支持踢下线。 */
    private String tokenVersionClaim = "ver";
}
