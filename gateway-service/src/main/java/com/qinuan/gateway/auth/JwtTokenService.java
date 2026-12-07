package com.qinuan.gateway.auth;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.qinuan.gateway.config.JwtProperties;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.interfaces.RSAPublicKey;
import java.text.ParseException;
import java.util.Date;

/**
 * 响应式无关的 JWT 本地校验组件（技术方案 6.5.3）。
 *
 * <p>仅做令牌自洽性校验：签名、过期时间、标准 claim 解析。
 * 会话是否有效（登出/踢下线/黑名单）属于 Redis 侧判定，见 {@link RedisSessionService}。
 *
 * <p>不启用 Spring Security OAuth2 Resource Server 自动装配，避免引入额外过滤链与
 * Servlet/安全默认配置，保持网关治理逻辑显式可控。支持 HS256 / RS256 两种算法。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtTokenService {

    private final JwtProperties jwtProperties;

    private JWSVerifier jwsVerifier;

    private JWSAlgorithm expectedAlgorithm;

    @PostConstruct
    public void init() {
        String algorithm = jwtProperties.getAlgorithm();
        if (JWSAlgorithm.RS256.getName().equals(algorithm)) {
            this.expectedAlgorithm = JWSAlgorithm.RS256;
            this.jwsVerifier = buildRsaVerifier();
        } else if (JWSAlgorithm.HS256.getName().equals(algorithm)) {
            this.expectedAlgorithm = JWSAlgorithm.HS256;
            this.jwsVerifier = buildHmacVerifier();
        } else {
            throw new IllegalStateException("不支持的 JWT 签名算法: " + algorithm + "，当前仅支持 HS256/RS256");
        }
        log.info("JWT 校验器初始化完成 algorithm={}", expectedAlgorithm.getName());
    }

    /**
     * 校验并解析令牌，失败统一抛 {@link JwtVerificationException}。
     */
    public JWTClaimsSet verifyAndParse(String token) {
        try {
            SignedJWT signedJwt = SignedJWT.parse(token);

            if (!expectedAlgorithm.equals(signedJwt.getHeader().getAlgorithm())) {
                throw new JwtVerificationException("JWT 签名算法不匹配，期望 " + expectedAlgorithm.getName());
            }

            if (!signedJwt.verify(jwsVerifier)) {
                throw new JwtVerificationException("JWT 签名校验失败");
            }

            JWTClaimsSet claims = signedJwt.getJWTClaimsSet();
            Date expirationTime = claims.getExpirationTime();
            if (expirationTime == null) {
                throw new JwtVerificationException("JWT 缺少 exp 过期时间声明");
            }
            long skewMillis = jwtProperties.getClockSkewSeconds() * 1000L;
            if (expirationTime.getTime() + skewMillis < System.currentTimeMillis()) {
                throw new JwtVerificationException("JWT 已过期");
            }
            return claims;
        } catch (JwtVerificationException ex) {
            throw ex;
        } catch (ParseException ex) {
            throw new JwtVerificationException("JWT 格式无法解析", ex);
        } catch (Exception ex) {
            throw new JwtVerificationException("JWT 校验发生异常: " + ex.getMessage(), ex);
        }
    }

    /**
     * 把 claim 集转换为网关认证上下文（不做会话存在性判断）。
     */
    public AuthenticationContext toAuthenticationContext(JWTClaimsSet claims) {
        try {
            String domainCode = claims.getStringClaim(jwtProperties.getDomainClaim());
            IdentityDomain domain = IdentityDomain.of(domainCode);
            if (domain == null) {
                throw new JwtVerificationException("JWT 缺少合法身份域 claim: " + jwtProperties.getDomainClaim());
            }

            String subjectId = claims.getStringClaim(jwtProperties.getSubjectIdClaim());
            if (!StringUtils.hasText(subjectId)) {
                throw new JwtVerificationException("JWT 缺少主体 claim: " + jwtProperties.getSubjectIdClaim());
            }

            Long tokenVersion = claims.getLongClaim(jwtProperties.getTokenVersionClaim());
            Date expiration = claims.getExpirationTime();

            return AuthenticationContext.builder()
                    .jti(claims.getJWTID())
                    .domain(domain)
                    .subjectId(subjectId)
                    .username(claims.getStringClaim(jwtProperties.getUsernameClaim()))
                    .tokenVersion(tokenVersion)
                    .expiresAt(expiration == null ? null : expiration.getTime())
                    .build();
        } catch (JwtVerificationException ex) {
            throw ex;
        } catch (ParseException ex) {
            throw new JwtVerificationException("JWT claim 解析失败", ex);
        }
    }

    private JWSVerifier buildHmacVerifier() {
        byte[] secretBytes = jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < 32) {
            throw new IllegalStateException("HS256 密钥长度必须 ≥ 32 字节（256 位），当前 " + secretBytes.length);
        }
        try {
            return new MACVerifier(secretBytes);
        } catch (Exception ex) {
            throw new IllegalStateException("初始化 HS256 校验器失败", ex);
        }
    }

    private JWSVerifier buildRsaVerifier() {
        String location = jwtProperties.getPublicKeyLocation();
        if (!StringUtils.hasText(location)) {
            throw new IllegalStateException("RS256 模式必须配置 qinuan.gateway.jwt.public-key-location");
        }
        try {
            Resource resource = new DefaultResourceLoader().getResource(location);
            String pem = resource.getContentAsString(StandardCharsets.UTF_8);
            RSAKey rsaKey = RSAKey.parseFromPEMEncodedObjects(pem).toRSAKey();
            RSAPublicKey publicKey = rsaKey.toRSAPublicKey();
            return new RSASSAVerifier(publicKey);
        } catch (Exception ex) {
            throw new IllegalStateException("加载 RS256 公钥失败: " + location, ex);
        }
    }
}
