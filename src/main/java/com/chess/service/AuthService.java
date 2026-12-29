package com.chess.service;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.time.Instant;
import java.util.Date;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final String secret;
    private final long expirationSeconds;
    private final String issuer;

    public AuthService(
            @Value("${chess.jwt.secret}") String secret,
            @Value("${chess.jwt.expiration-seconds}") long expirationSeconds,
            @Value("${chess.jwt.issuer}") String issuer) {
        this.secret = secret;
        this.expirationSeconds = expirationSeconds;
        this.issuer = issuer;
    }

    public String generateToken(String playerId, String username) {
        Instant now = Instant.now();
        Date issuedAt = Date.from(now);
        Date expiry = Date.from(now.plusSeconds(expirationSeconds));

        return Jwts.builder()
                .setSubject(playerId)
                .setIssuer(issuer)
                .setIssuedAt(issuedAt)
                .setExpiration(expiry)
                .claim("username", username)
                .signWith(signingKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    public boolean isTokenValid(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    public String getPlayerId(String token) {
        return parseClaims(token).getBody().getSubject();
    }

    public String getUsername(String token) {
        Object username = parseClaims(token).getBody().get("username");
        return username != null ? username.toString() : null;
    }

    private Jws<Claims> parseClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(signingKey())
                .build()
                .parseClaimsJws(token);
    }

    private Key signingKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }
}

