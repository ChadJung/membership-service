package com.domain.membership.common.auth;

import com.domain.membership.common.type.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

/**
 * Single source of truth for the JWT contract shared across services:
 * auth-service issues tokens, api-gateway verifies them. Both must agree on
 * the signing key (JWT_SECRET env) and claim names, so that contract lives
 * here instead of being duplicated per service.
 */
public class JwtSupport {

    public static final String CLAIM_EMAIL = "email";
    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_TYPE = "typ";
    public static final String TYPE_ACCESS = "access";
    public static final String TYPE_REFRESH = "refresh";

    private final SecretKey key;
    private final long accessTtlMillis;
    private final long refreshTtlMillis;

    public JwtSupport(String secret, long accessTtlMillis, long refreshTtlMillis) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTtlMillis = accessTtlMillis;
        this.refreshTtlMillis = refreshTtlMillis;
    }

    public String issueAccessToken(Long accountId, String email, Role role) {
        return issue(accountId, email, role, TYPE_ACCESS, accessTtlMillis);
    }

    public String issueRefreshToken(Long accountId, String email, Role role) {
        return issue(accountId, email, role, TYPE_REFRESH, refreshTtlMillis);
    }

    private String issue(Long accountId, String email, Role role, String type, long ttlMillis) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(accountId))
                .claim(CLAIM_EMAIL, email)
                .claim(CLAIM_ROLE, role.name())
                .claim(CLAIM_TYPE, type)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(ttlMillis)))
                .signWith(key)
                .compact();
    }

    /**
     * Parses and validates signature/expiry. Throws JwtException (including
     * ExpiredJwtException) on any invalid token — callers must catch it.
     */
    public Claims parse(String token) throws JwtException {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public static Long accountId(Claims claims) {
        return Long.valueOf(claims.getSubject());
    }

    public static Role role(Claims claims) {
        return Role.valueOf(claims.get(CLAIM_ROLE, String.class));
    }
}
