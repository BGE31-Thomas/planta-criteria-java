package com.java.planta_criteria.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.ExpiredJwtException;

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

        return claims;
    }

    public String generateToken(UserDetails userdetails) {

        Date now = new Date();
        Date expiry = new Date(
            now.getTime() + expiration
        );
       
        return Jwts.builder()
            .subject(userdetails.getUsername())
            .issuedAt(now)
            .expiration(expiry)
            .signWith(secretKey)
            .compact();
    }

    public String extractUsername(String token) {

        return extractAllClaims(token)
            .getSubject();
    }

    public boolean isTokenValid(
        String token,
        UserDetails userDetails
    ) {

        String username = extractUsername(token);

        boolean usernameMatch =
            username.equals(userDetails.getUsername());

        boolean expired = isTokenExpired(token);

        return usernameMatch && !expired;
    }

    private boolean isTokenExpired(String token) {

        return extractAllClaims(token)
            .getExpiration()
            .before(new Date());
    }

    private Claims extractAllClaims(String token) {

        return Jwts.parser()
            .verifyWith(secretKey)
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }
}
