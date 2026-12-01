package com.java.planta_criteria.auth;

import com.java.planta_criteria.auth.dto.AuthResponse;
import com.java.planta_criteria.auth.dto.ForgotPasswordDto;
import com.java.planta_criteria.auth.dto.LoginRequest;
import com.java.planta_criteria.auth.dto.PasswordResetDto;
import com.java.planta_criteria.auth.dto.RegisterDto;

import jakarta.validation.Valid;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RequestMapping("/api/auth")
@RestController
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @RequestBody LoginRequest request
    ) {
        AuthResponse response = authService.login(request);
        return ResponseEntity.ok(response);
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
        @RequestParam String token
    ) {
        authService.verifyAccount(token);

        return ResponseEntity.ok(
            Map.of("message", "Votre compte a été activé avec succès.")
        );
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(
        @Valid @RequestBody ForgotPasswordDto dto
    ) {

        authService.forgotPassword(dto.email());

        return ResponseEntity.ok(
            Map.of(
                "message",
                "Si cette adresse correspond à un compte, un email de réinitialisation a été envoyé."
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
}
