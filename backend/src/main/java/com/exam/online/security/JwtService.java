package com.exam.online.security;

import com.exam.online.common.BizException;
import com.exam.online.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * JWT 签发与校验。
 * 令牌采用「JWT 自校验 + Redis 白名单」双机制：签名与过期时间由 JWT 保证，
 * 注销 / 强制下线通过删除 Redis 键立即失效，满足“令牌可失效”指标。
 */
@Service
public class JwtService {

    private static final String TOKEN_KEY_PREFIX = "exam:token:";

    private final StringRedisTemplate redis;
    private final SecretKey secretKey;
    private final long expireSeconds;

    public JwtService(JwtProperties properties, StringRedisTemplate redis) {
        this.redis = redis;
        this.secretKey = Keys.hmacShaKeyFor(properties.getSecret().getBytes(StandardCharsets.UTF_8));
        this.expireSeconds = properties.getExpireMinutes() * 60;
    }

    public record IssuedToken(String token, String jti, long expiresIn) {
    }

    public IssuedToken issue(User user) {
        String jti = UUID.randomUUID().toString().replace("-", "");
        Instant now = Instant.now();
        String token = Jwts.builder()
                .id(jti)
                .subject(String.valueOf(user.getId()))
                .claim("username", user.getUsername())
                .claim("role", user.getRole())
                .claim("realName", user.getRealName())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(expireSeconds)))
                .signWith(secretKey)
                .compact();
        redis.opsForValue().set(TOKEN_KEY_PREFIX + jti, String.valueOf(user.getId()),
                Duration.ofSeconds(expireSeconds));
        return new IssuedToken(token, jti, expireSeconds);
    }

    /**
     * 校验签名/有效期并核对 Redis 白名单，任何一项不通过都视为未认证。
     */
    public LoginUser verify(String token) {
        Claims claims;
        try {
            claims = Jwts.parser().verifyWith(secretKey).build()
                    .parseSignedClaims(token).getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            throw BizException.unauthorized("登录状态无效或已过期");
        }
        String jti = claims.getId();
        Boolean active = jti != null && Boolean.TRUE.equals(redis.hasKey(TOKEN_KEY_PREFIX + jti));
        if (!active) {
            throw BizException.unauthorized("登录状态已失效，请重新登录");
        }
        return new LoginUser(
                Long.valueOf(claims.getSubject()),
                claims.get("username", String.class),
                claims.get("realName", String.class),
                claims.get("role", String.class));
    }

    /** 注销：删除白名单键，令牌立即失效（不依赖 JWT 自然过期）。 */
    public void revoke(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(secretKey).build()
                    .parseSignedClaims(token).getPayload();
            redis.delete(TOKEN_KEY_PREFIX + claims.getId());
        } catch (JwtException | IllegalArgumentException ignored) {
            // 令牌本身已无效，无需处理
        }
    }
}