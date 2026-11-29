package com.nexora.security;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtService {
    public static final long EXPIRES_SECONDS = 8 * 60 * 60;
    private final SecretKey key;

    public JwtService(@Value("${nexora.jwt.secret:}") String secret) {
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("NEXORA_JWT_SECRET must contain at least 32 UTF-8 bytes. Set it in the VS Code PowerShell terminal before starting the backend.");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String createToken(Long studentId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(studentId.toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(EXPIRES_SECONDS)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public Long studentIdIfValid(String token) {
        try {
            String value = Jwts.parser().verifyWith(key).build()
                    .parseSignedClaims(token).getPayload().getSubject();
            long id = Long.parseLong(value);
            return id > 0 ? id : null;
        } catch (JwtException | IllegalArgumentException ex) {
            return null;
        }
    }
}
