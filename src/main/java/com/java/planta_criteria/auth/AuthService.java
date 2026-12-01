package com.java.planta_criteria.auth;

import com.java.planta_criteria.auth.dto.AuthResponse;
import com.java.planta_criteria.auth.dto.LoginRequest;
import com.java.planta_criteria.auth.dto.RegisterDto;
import com.java.planta_criteria.email.EmailService;
import com.java.planta_criteria.security.JwtService;
import com.java.planta_criteria.user.Users;

import jakarta.transaction.Transactional;

import com.java.planta_criteria.user.UserRepository;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Set;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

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
        EmailService emailService
    ) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    public AuthResponse login(LoginRequest request) {

        Authentication authentication =
            authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                    request.email(),
                    request.password()
                )
            );

        UserDetails userDetails =
            (UserDetails) authentication.getPrincipal();

        Users user =
            userRepository.findByEmail(request.email())
                .orElseThrow();

        String token = jwtService.generateToken(userDetails);

        return new AuthResponse(
            token,
            user.getId(),
            user.getEmail(),
            user.getUsername()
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
        user.setRoles(Set.of("ROLE_USER"));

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

    
}