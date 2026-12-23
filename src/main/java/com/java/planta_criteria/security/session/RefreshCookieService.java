package com.java.planta_criteria.security.session;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Service
public class RefreshCookieService {

    public static final String COOKIE_NAME =
        "pc_refresh_token";

    private final boolean secure;

    public RefreshCookieService(
        @Value("${app.auth.cookie-secure:true}")
        boolean secure
    ) {
        this.secure = secure;
    }

    public ResponseCookie create(SessionGrant session) {

        long remainingSeconds = Math.max(
            0L,
            Duration.between(
                Instant.now(),
                session.expiresAt().toInstant()
            ).getSeconds()
        );

        return buildCookie(
            session.refreshToken(),
            remainingSeconds
        );
    }

    public ResponseCookie clear() {

        return buildCookie("", 0);
    }

    private ResponseCookie buildCookie(
        String value,
        long maxAge
    ) {

        return ResponseCookie
            .from(COOKIE_NAME, value)
            .httpOnly(true)
            .secure(secure)
            .sameSite("Strict")
            .path("/api/auth")
            .maxAge(maxAge)
            .build();
    }
}
