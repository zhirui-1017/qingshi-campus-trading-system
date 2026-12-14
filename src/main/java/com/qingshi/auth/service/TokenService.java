package com.qingshi.auth.service;

import com.qingshi.auth.config.JwtProperties;
import com.qingshi.auth.exception.UnauthorizedException;
import com.qingshi.user.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import java.time.Duration;

@Service
public class TokenService {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String REVOKED_KEY_PREFIX = "auth:revoked:";

    private final JwtProperties properties;
    private final SecretKey signingKey;
    private final StringRedisTemplate stringRedisTemplate;

    public TokenService(JwtProperties properties, StringRedisTemplate stringRedisTemplate) {
        this.properties = properties;
        this.signingKey = Keys.hmacShaKeyFor(sha256(properties.getSecret()));
        this.stringRedisTemplate = stringRedisTemplate;
    }

    public String generateToken(User user) {
        Instant now = Instant.now();
        Instant expiration = now.plusSeconds(properties.getExpirationSeconds());
        return Jwts.builder()
                .subject(String.valueOf(user.getId()))
                .claim("userId", user.getId())
                .claim("authStatus", user.getAuthStatus())
                .id(UUID.randomUUID().toString())
                .issuer(properties.getIssuer())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiration))
                .signWith(signingKey)
                .compact();
    }

    public TokenAuthentication parseRequest(HttpServletRequest request) {
        String token = extractBearerToken(request);
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .requireIssuer(properties.getIssuer())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            Object userIdClaim = claims.get("userId");
            Long userId = userIdClaim instanceof Number number
                    ? number.longValue()
                    : Long.valueOf(claims.getSubject());
            String authStatus = claims.get("authStatus", String.class);
            String tokenId = claims.getId();
            Instant expiresAt = claims.getExpiration().toInstant();
            if (tokenId == null || Boolean.TRUE.equals(stringRedisTemplate.hasKey(REVOKED_KEY_PREFIX + tokenId))) {
                throw new UnauthorizedException("登录凭证已失效，请重新登录");
            }
            return new TokenAuthentication(userId, authStatus, tokenId, expiresAt);
        } catch (ExpiredJwtException exception) {
            throw new UnauthorizedException("登录凭证已过期，请重新登录");
        } catch (JwtException | IllegalArgumentException exception) {
            throw new UnauthorizedException("无效的登录凭证");
        }
    }

    public long getExpirationSeconds() {
        return properties.getExpirationSeconds();
    }

    public void revoke(TokenAuthentication authentication) {
        Duration ttl = Duration.between(Instant.now(), authentication.expiresAt());
        if (!ttl.isNegative() && !ttl.isZero()) {
            stringRedisTemplate.opsForValue()
                    .set(REVOKED_KEY_PREFIX + authentication.tokenId(), "1", ttl);
        }
    }

    private String extractBearerToken(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {
            throw new UnauthorizedException("请先登录");
        }
        String token = authorization.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            throw new UnauthorizedException("请先登录");
        }
        return token;
    }

    private byte[] sha256(String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("jwt.secret must not be blank");
        }
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(secret.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    public record TokenAuthentication(Long userId, String authStatus, String tokenId, Instant expiresAt) {
    }
}
