package com.java.planta_criteria.security;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Encoders;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;

import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private SecretKey secretKey;

    private JwtService jwtService;

    @BeforeEach
    void setUp() {

        secretKey = Jwts.SIG.HS256.key().build();

        String secret = Encoders.BASE64.encode(
            secretKey.getEncoded()
        );

        jwtService = new JwtService(
            secret,
            600_000L
        );
    }

    @Test
    void doitAccepterUnJwtSigneValide() {

        String token = Jwts.builder()
            .subject("test@example.com")
            .claim("sid", UUID.randomUUID().toString())
            .expiration(
                Date.from(Instant.now().plusSeconds(600))
            )
            .signWith(secretKey)
            .compact();

        assertEquals(
            "test@example.com",
            jwtService.parseAccessToken(token).getSubject()
        );
    }

    @Test
    void doitRejeterUnJwtCompresseDeflate() {

        String token = Jwts.builder()
            .subject("test@example.com")
            .claim("sid", UUID.randomUUID().toString())
            .expiration(
                Date.from(Instant.now().plusSeconds(600))
            )
            .compressWith(Jwts.ZIP.DEF)
            .signWith(secretKey)
            .compact();

        assertThrows(
            JwtException.class,
            () -> jwtService.parseAccessToken(token)
        );
    }

    @Test
    void doitRejeterUnJwtCompresseGzip() {

        String token = Jwts.builder()
            .subject("test@example.com")
            .claim("sid", UUID.randomUUID().toString())
            .expiration(
                Date.from(Instant.now().plusSeconds(600))
            )
            .compressWith(Jwts.ZIP.GZIP)
            .signWith(secretKey)
            .compact();

        assertThrows(
            JwtException.class,
            () -> jwtService.parseAccessToken(token)
        );
    }

    @Test
    void doitRejeterUnJwtChiffre() {

        SecretKey encryptionKey =
            Jwts.ENC.A256GCM.key().build();

        String token = Jwts.builder()
            .subject("test@example.com")
            .claim("sid", UUID.randomUUID().toString())
            .expiration(
                Date.from(Instant.now().plusSeconds(600))
            )
            .encryptWith(
                encryptionKey,
                Jwts.ENC.A256GCM
            )
            .compact();

        assertThrows(
            JwtException.class,
            () -> jwtService.parseAccessToken(token)
        );
    }
}
