package com.java.planta_criteria.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import com.java.planta_criteria.user.Users;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Service
public class JwtService {

    private final SecretKey secretKey;
    private final long expiration;

    public JwtService(
        @Value("${jwt.secret}") String secret,
        @Value("${jwt.expiration:3600000}") long expiration
    ) {
        this.secretKey = Keys.hmacShaKeyFor(
            secret.getBytes(StandardCharsets.UTF_8)
        );

        this.expiration = expiration;
    }

    public String generateToken(UserDetails userdetails) {

        Date now = new Date();
        Date expiry = new Date(
            now.getTime() + expiration
        );
        System.out.println("Jwt username : " + userdetails.getUsername());
       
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
