package com.yaz.youthconnect.security;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.yaz.youthconnect.users.User;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Issues and verifies access tokens. Claims mirror djangorestframework-simplejwt:
 * {@code token_type=access, exp, iat, jti, id=<user id>}.
 */
@Service
public class JwtService {

    private final SecretKey key;
    private final Duration accessLifetime;

    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.access-token-days}") long accessTokenDays) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("SECRET_KEY must be at least 32 characters for HS256 JWT signing.");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.accessLifetime = Duration.ofDays(accessTokenDays);
    }

    public String createAccessToken(User user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .claim("token_type", "access")
                .claim("id", user.getId())
                .id(UUID.randomUUID().toString().replace("-", ""))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(accessLifetime)))
                .signWith(key)
                .compact();
    }

    /**
     * Returns the user id stored in a valid access token.
     *
     * @throws JwtException if the token is invalid, expired or not an access token
     */
    public Long parseUserId(String token) {
        Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        if (!"access".equals(claims.get("token_type", String.class))) {
            throw new JwtException("Token has wrong type");
        }
        Object id = claims.get("id");
        if (id instanceof Number n) {
            return n.longValue();
        }
        if (id != null) {
            return Long.parseLong(id.toString());
        }
        throw new JwtException("Token contained no recognizable user identification");
    }
}
