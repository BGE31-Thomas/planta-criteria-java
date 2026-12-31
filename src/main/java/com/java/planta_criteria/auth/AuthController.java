package com.java.planta_criteria.auth;

import com.java.planta_criteria.auth.dto.AuthResponse;
import com.java.planta_criteria.auth.dto.ForgotPasswordDto;
import com.java.planta_criteria.auth.dto.LoginRequest;
import com.java.planta_criteria.auth.dto.PasswordResetDto;
import com.java.planta_criteria.auth.dto.RegisterDto;
import com.java.planta_criteria.security.session.RefreshCookieService;

import jakarta.validation.Valid;

import java.util.Map;
import java.util.Optional;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RequestMapping("/api/auth")
@RestController
public class AuthController {

    private final AuthService authService;

    private final RefreshCookieService refreshCookieService;

    public AuthController(
        AuthService authService,
        RefreshCookieService refreshCookieService) {
        this.authService = authService;
        this.refreshCookieService = refreshCookieService;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(

        @Valid @RequestBody LoginRequest request,

        @CookieValue(
            name = RefreshCookieService.COOKIE_NAME,
            required = false
        )
        String previousRefreshToken

    ) {

        SessionAuthResult result = authService.login(
            request,
            previousRefreshToken
        );

        ResponseCookie cookie =
            refreshCookieService.create(
                result.session()
            );

        return ResponseEntity.ok()

            .header(
                HttpHeaders.SET_COOKIE,
                cookie.toString()
            )

            .cacheControl(CacheControl.noStore())

            .body(result.response());
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, String>> register(
        @Valid @RequestBody RegisterDto dto
    ) {
        authService.register(dto);

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(Map.of(
                "message",
                "Votre compte a été créé. Consultez votre messagerie pour l'activer."
            ));
    }

    @GetMapping("/verify")
    public ResponseEntity<Map<String, String>> verify(
        @RequestParam(name = "token", required = false)
        String token
    ) {

        authService.verifyAccount(token);

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(Map.of(
                "message",
                "Votre compte a été activé avec succès."
            ));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(
        @Valid @RequestBody ForgotPasswordDto dto
    ) {

        authService.forgotPassword(dto.email());

        return ResponseEntity.ok(
            Map.of(
                "message",
                "Si cette adresse correspond à un compte, " +
                "un email de réinitialisation vous sera envoyé."
            )
        );
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(
        @Valid @RequestBody PasswordResetDto dto
    ) {

        authService.resetPassword(dto);

        return ResponseEntity.ok(
            Map.of("message", "Votre mot de passe a été modifié.")
        );
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(

        @CookieValue(
            name = RefreshCookieService.COOKIE_NAME,
            required = false
        )
        String refreshToken

    ) {

        Optional<SessionAuthResult> result =
            authService.refresh(refreshToken);

        if (result.isEmpty()) {

            return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)

                .header(
                    HttpHeaders.SET_COOKIE,
                    refreshCookieService.clear().toString()
                )

                .cacheControl(CacheControl.noStore())

                .build();
        }

        SessionAuthResult renewed = result.get();

        return ResponseEntity.ok()

            .header(
                HttpHeaders.SET_COOKIE,
                refreshCookieService.create(
                    renewed.session()
                ).toString()
            )

            .cacheControl(CacheControl.noStore())

            .body(renewed.response());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(

        @CookieValue(
            name = RefreshCookieService.COOKIE_NAME,
            required = false
        )
        String refreshToken

    ) {

        authService.logout(refreshToken);

        return ResponseEntity.noContent()

            .header(
                HttpHeaders.SET_COOKIE,
                refreshCookieService.clear().toString()
            )

            .cacheControl(CacheControl.noStore())

            .build();
    }

    @GetMapping("/csrf")
    public ResponseEntity<Void> csrf(CsrfToken csrfToken) {

        csrfToken.getToken();

        return ResponseEntity.noContent()
            .cacheControl(CacheControl.noStore())
            .build();
    }
}
