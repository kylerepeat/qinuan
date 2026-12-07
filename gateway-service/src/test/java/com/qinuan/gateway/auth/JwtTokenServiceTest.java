package com.qinuan.gateway.auth;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.qinuan.gateway.config.JwtProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link JwtTokenService} 单元测试：HS256 正常解析、过期、签名错误、claim 缺失等场景，
 * 不启动 Spring 容器，不依赖 Redis/Consul。
 */
class JwtTokenServiceTest {

    private static final String SECRET = "test-secret-key-for-unit-tests-must-be-at-least-32-bytes-001";

    private JwtTokenService jwtTokenService;
    private JwtProperties properties;

    @BeforeEach
    void setUp() {
        properties = new JwtProperties();
        properties.setAlgorithm("HS256");
        properties.setSecret(SECRET);
        properties.setClockSkewSeconds(5);
        jwtTokenService = new JwtTokenService(properties);
        jwtTokenService.init();
    }

    @Test
    @DisplayName("合法令牌：签名/过期校验通过并解析出身份域与主体")
    void shouldParseValidToken() throws Exception {
        String token = signToken(new JWTClaimsSet.Builder()
                .jwtID("jti-1")
                .subject("user-1")
                .claim("dom", "APP")
                .claim("uid", "1001")
                .claim("username", "13800000000")
                .claim("ver", 2L)
                .expirationTime(new Date(System.currentTimeMillis() + 60_000L))
                .build());

        JWTClaimsSet claims = jwtTokenService.verifyAndParse(token);
        AuthenticationContext context = jwtTokenService.toAuthenticationContext(claims);

        assertThat(context.getJti()).isEqualTo("jti-1");
        assertThat(context.getDomain()).isEqualTo(IdentityDomain.APP);
        assertThat(context.getSubjectId()).isEqualTo("1001");
        assertThat(context.getUsername()).isEqualTo("13800000000");
        assertThat(context.getTokenVersion()).isEqualTo(2L);
    }

    @Test
    @DisplayName("过期令牌：超出时钟偏移容忍后抛 JwtVerificationException")
    void shouldRejectExpiredToken() throws Exception {
        String token = signToken(new JWTClaimsSet.Builder()
                .jwtID("jti-expired")
                .claim("dom", "ADMIN")
                .claim("uid", "2001")
                .expirationTime(new Date(System.currentTimeMillis() - 60_000L))
                .build());

        assertThatThrownBy(() -> jwtTokenService.verifyAndParse(token))
                .isInstanceOf(JwtVerificationException.class)
                .hasMessageContaining("过期");
    }

    @Test
    @DisplayName("伪造签名：使用不同密钥签名的令牌被拒绝")
    void shouldRejectBadSignature() throws Exception {
        JwtProperties otherProps = new JwtProperties();
        otherProps.setAlgorithm("HS256");
        otherProps.setSecret("another-secret-key-also-at-least-32-bytes-long-999");
        String token = signToken(otherProps.getSecret(), new JWTClaimsSet.Builder()
                .jwtID("jti-forged")
                .claim("dom", "APP")
                .claim("uid", "1002")
                .expirationTime(new Date(System.currentTimeMillis() + 60_000L))
                .build());

        assertThatThrownBy(() -> jwtTokenService.verifyAndParse(token))
                .isInstanceOf(JwtVerificationException.class);
    }

    @Test
    @DisplayName("非法格式：非 JWT 字符串直接拒绝")
    void shouldRejectMalformedToken() {
        assertThatThrownBy(() -> jwtTokenService.verifyAndParse("not-a-jwt"))
                .isInstanceOf(JwtVerificationException.class);
    }

    @Test
    @DisplayName("身份域 claim 非法：转换认证上下文时拒绝")
    void shouldRejectUnknownDomain() throws Exception {
        String token = signToken(new JWTClaimsSet.Builder()
                .jwtID("jti-bad-domain")
                .claim("dom", "HACKER")
                .claim("uid", "1003")
                .expirationTime(new Date(System.currentTimeMillis() + 60_000L))
                .build());

        JWTClaimsSet claims = jwtTokenService.verifyAndParse(token);
        assertThatThrownBy(() -> jwtTokenService.toAuthenticationContext(claims))
                .isInstanceOf(JwtVerificationException.class)
                .hasMessageContaining("身份域");
    }

    @Test
    @DisplayName("IdentityDomain 安全解析：非法编码返回 null 而非抛异常")
    void identityDomainOfShouldReturnNullForUnknownCode() {
        assertThat(IdentityDomain.of(null)).isNull();
        assertThat(IdentityDomain.of("  ")).isNull();
        assertThat(IdentityDomain.of("UNKNOWN")).isNull();
        assertThat(IdentityDomain.of("app")).isEqualTo(IdentityDomain.APP);
        assertThat(IdentityDomain.of("DEALER")).isEqualTo(IdentityDomain.DEALER);
    }

    private String signToken(JWTClaimsSet claimsSet) throws Exception {
        return signToken(SECRET, claimsSet);
    }

    private String signToken(String secret, JWTClaimsSet claimsSet) throws Exception {
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claimsSet);
        jwt.sign(new MACSigner(secret.getBytes()));
        return jwt.serialize();
    }
}
