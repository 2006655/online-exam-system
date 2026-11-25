package com.exam.online.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "exam.jwt")
public class JwtProperties {

    /** 签名密钥，长度 ≥ 32 字节；生产环境必须通过 JWT_SECRET 覆盖。 */
    private String secret = "local-dev-only-jwt-secret-please-override-32bytes";

    private long expireMinutes = 120;

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public long getExpireMinutes() {
        return expireMinutes;
    }

    public void setExpireMinutes(long expireMinutes) {
        this.expireMinutes = expireMinutes;
    }
}