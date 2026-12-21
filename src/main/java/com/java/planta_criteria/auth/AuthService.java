package com.java.planta_criteria.auth;

import com.java.planta_criteria.auth.dto.AuthResponse;
import com.java.planta_criteria.auth.dto.LoginRequest;
import com.java.planta_criteria.auth.dto.PasswordResetDto;
import com.java.planta_criteria.auth.dto.RegisterDto;
import com.java.planta_criteria.email.EmailService;
import com.java.planta_criteria.security.JwtService;
import com.java.planta_criteria.security.UserRoles;
import com.java.planta_criteria.security.ratelimit.RateLimitService;
import com.java.planta_criteria.user.Users;

import jakarta.transaction.Transactional;

import com.java.planta_criteria.user.UserRepository;

import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Set;
import java.security.MessageDigest;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final RateLimitService rateLimitService;
    private final SecureRandom secureRandom = new SecureRandom();

    private String generateVerificationToken() {

        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);

        return Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(bytes);
    }

    public AuthService(
        AuthenticationManager authenticationManager,
        JwtService jwtService,
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        EmailService emailService,
        RateLimitService rateLimitService
    ) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.rateLimitService = rateLimitService;
    }

    public AuthResponse login(LoginRequest request) {

        String email = request.email()
            .trim()
            .toLowerCase(Locale.ROOT);

        rateLimitService.require(
            RateLimitService.Rule.LOGIN_ACCOUNT,
            email
        );

        Authentication authentication =
            authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                    email,
                    request.password()
                )
            );

        UserDetails userDetails =
            (UserDetails) authentication.getPrincipal();

        Users user =
            userRepository.findByEmail(email)
                .orElseThrow();

        String token = jwtService.generateToken(userDetails);

        return new AuthResponse(
            token,
            user.getId(),
            user.getEmail(),
            user.getUsername(),
            user.getRoles()
        );
    }

    @Transactional
    public void register(RegisterDto dto) {

        if (userRepository.existsByEmail(dto.getEmail())) {
            throw new EmailAlreadyUsedException(dto.getEmail());
        }

        if (userRepository.existsByUsername(dto.getUsername())) {
            throw new UsernameAlreadyUsedException();
        }

        Users user = new Users();

        user.setEmail(dto.getEmail());
        user.setUsername(dto.getUsername());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));

        user.setVerified(false);
        user.setRoles(Set.of(UserRoles.USER));

        String token = generateVerificationToken();

        user.setVerificationToken(token);
        user.setVerificationTokenExpiration(
            LocalDateTime.now().plusHours(24)
        );

        userRepository.save(user);

        emailService.sendVerificationEmail(user.getEmail(), token);
    }

    @Transactional
    public void verifyAccount(String token) {

        Users user = userRepository.findByVerificationToken(token)
            .orElseThrow(() -> new IllegalArgumentException(
                "Ce lien de confirmation est invalide."
            ));

        if (user.isVerified()) {
            throw new IllegalStateException(
                "Ce compte est déjà activé."
            );
        }

        if (user.getVerificationTokenExpiration() == null ||
            user.getVerificationTokenExpiration().isBefore(LocalDateTime.now())) {

            throw new IllegalStateException(
                "Ce lien de confirmation a expiré."
            );
        }

        user.setVerified(true);
        user.setVerificationToken(null);
        user.setVerificationTokenExpiration(null);

        userRepository.save(user);
    }

    @Transactional
    public void forgotPassword(String email) {

        String accountEmail = email
            .trim()
            .toLowerCase(Locale.ROOT);

        rateLimitService.require(
            RateLimitService.Rule.FORGOT_ACCOUNT,
            accountEmail
        );

        userRepository.findByEmail(email).ifPresent(user -> {

            String token = generateResetToken();

            user.setResetToken(hashToken(token));

            user.setResetTokenExpiration(
                LocalDateTime.now().plusMinutes(30)
            );

            userRepository.save(user);

            emailService.sendPasswordResetEmail(
                user.getEmail(),
                token
            );
        });
    }

    @Transactional
    public void resetPassword(PasswordResetDto dto) {

        String hashedToken = hashToken(dto.getToken());

        Users user = userRepository
            .findByResetToken(hashedToken)
            .orElseThrow(() ->
                new RuntimeException("Lien de réinitialisation invalide.")
            );

        if (user.getResetTokenExpiration() == null ||
            user.getResetTokenExpiration().isBefore(LocalDateTime.now())) {

            throw new RuntimeException(
                "Le lien de réinitialisation a expiré."
            );
        }

        user.setPassword(
            passwordEncoder.encode(dto.getPassword())
        );

        user.setResetToken(null);
        user.setResetTokenExpiration(null);

        userRepository.save(user);
    }

    private String generateResetToken() {

        byte[] bytes = new byte[32];

        new SecureRandom().nextBytes(bytes);

        return Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(bytes);
    }

    private String hashToken(String token) {

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                token.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

}