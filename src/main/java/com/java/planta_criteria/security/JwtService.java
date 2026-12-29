package com.java.planta_criteria.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import com.java.planta_criteria.security.session.SessionGrant;

import javax.crypto.SecretKey;

import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;

@Service
public class JwtService {

    private final SecretKey secretKey;
    private final long expiration;
    private final JwtParser jwtParser;

    public JwtService(
        @Value("${jwt.secret}") String secret,
        @Value("${jwt.expiration}") long expiration
    ) {

        byte[] keyBytes = Decoders.BASE64.decode(secret);

        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
        this.expiration = expiration;

        this.jwtParser = Jwts.parser()
            .verifyWith(secretKey)
            .zip().clear().and()
            .enc().clear().and()
            .key().clear().and()
            .build();
    }

    public Claims parseAccessToken(String token) {

        Claims claims = jwtParser
            .parseSignedClaims(token)
            .getPayload();

        String subject = claims.getSubject();
        Date expirationDate = claims.getExpiration();

        if (subject == null || subject.isBlank()) {

            throw new MalformedJwtException(
                "Sujet du JWT manquant."
            );
        }

        if (expirationDate == null) {

            throw new MalformedJwtException(
                "Date d'expiration manquante."
            );
        }

        if (!expirationDate.after(new Date())) {

            throw new ExpiredJwtException(
                null,
                claims,
                "JWT expiré."
            );
        }

        String sessionId = claims.get(
            "sid",
            String.class
        );

        if (sessionId == null || sessionId.isBlank()) {

            throw new MalformedJwtException(
                "Identifiant de session manquant."
            );
        }

        try {

            UUID.fromString(sessionId);

        } catch (IllegalArgumentException e) {

            throw new MalformedJwtException(
                "Identifiant de session invalide."
            );
        }

        return claims;
    }

   public String generateToken(
        String email,
        Map<String, Object> claims,
        SessionGrant session
    ) {

        Instant now = Instant.now();

        Instant tokenExpiration =
            now.plusMillis(expiration);

        Instant sessionExpiration =
            session.expiresAt().toInstant();

        if (sessionExpiration.isBefore(tokenExpiration)) {

            tokenExpiration = sessionExpiration;
        }

        if (!tokenExpiration.isAfter(now)) {

            throw new IllegalStateException(
                "La session a expiré."
            );
        }

        return Jwts.builder()
            .claims(claims)
            .subject(email)
            .claim(
                "session_exp",
                session.expiresAt().toEpochSecond()
            )
            .id(UUID.randomUUID().toString())
            .claim(
                "sid",
                session.sessionId().toString()
            )
            .issuedAt(Date.from(now))
            .expiration(Date.from(tokenExpiration))
            .signWith(secretKey)
            .compact();
    }

    public String extractUsername(String token) {

        return parseAccessToken(token)
            .getSubject();
    }

    public boolean isTokenValid(
        String token,
        UserDetails userDetails
    ) {

        try {

            Claims claims = parseAccessToken(token);

            return claims.getSubject()
                .equals(userDetails.getUsername());

        } catch (JwtException | IllegalArgumentException e) {

            return false;
        }
    }

}
