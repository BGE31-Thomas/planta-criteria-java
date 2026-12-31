package com.java.planta_criteria.auth;

import com.java.planta_criteria.auth.dto.AuthResponse;
import com.java.planta_criteria.auth.dto.LoginRequest;
import com.java.planta_criteria.auth.dto.PasswordResetDto;
import com.java.planta_criteria.auth.dto.RegisterDto;
import com.java.planta_criteria.email.EmailService;
import com.java.planta_criteria.security.JwtService;
import com.java.planta_criteria.security.UserRoles;
import com.java.planta_criteria.security.ratelimit.RateLimitService;
import com.java.planta_criteria.security.session.AuthSessionService;
import com.java.planta_criteria.security.session.SessionGrant;
import com.java.planta_criteria.user.Users;
import com.java.planta_criteria.utils.ResetTokenUtils;

import jakarta.transaction.Transactional;

import com.java.planta_criteria.user.CustomUserDetailsService;
import com.java.planta_criteria.user.UserRepository;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HashMap;
import java.util.Set;

import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final RateLimitService rateLimitService;
    private final SecureRandom secureRandom = new SecureRandom();
    private final AuthSessionService authSessionService;
    private final CustomUserDetailsService userDetailsService;
    private final PasswordResetRequestService passwordResetRequestService;
    private final ApplicationEventPublisher eventPublisher;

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
        RateLimitService rateLimitService,
        AuthSessionService authSessionService,
        CustomUserDetailsService userDetailsService,
        PasswordResetRequestService passwordResetRequestService,
        ApplicationEventPublisher applicationEventPublisher
    ) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.rateLimitService = rateLimitService;
        this.authSessionService = authSessionService;
        this.userDetailsService = userDetailsService;
        this.passwordResetRequestService = passwordResetRequestService;
        this.eventPublisher = applicationEventPublisher;
    }

    @Transactional
    public SessionAuthResult login(
        LoginRequest request,
        String previousRefreshToken
    ) {

        String email = request.email().trim();

        // 1. Vérification du Rate Limiting
        rateLimitService.require(
            RateLimitService.Rule.LOGIN_ACCOUNT,
            email.toLowerCase(Locale.ROOT)
        );

        // 2. Récupération et verrouillage de l'utilisateur
        Optional<Users> lockedUser =
            userRepository.findByEmailForUpdate(email.toLowerCase(Locale.ROOT));

        // 3. Authentification par Spring Security
        Authentication authentication =
            authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                    email,
                    request.password()
                )
            );

        // 4. Récupération de l'utilisateur authentifié
        Users user = lockedUser
            .filter(u ->
                u.getEmail().equals(authentication.getName())
            )
            .orElseThrow(() ->
                new BadCredentialsException(
                    "Identifiants incorrects."
                )
            );

        // 5. Révocation de l'ancienne session du navigateur
        authSessionService.revokeByRefreshToken(
            previousRefreshToken
        );

        // 6. Création d'une nouvelle session
        SessionGrant session =
            authSessionService.createSession(
                user.getId()
            );

        // 7. Génération du JWT et construction de la réponse
        return buildSessionResult(user, session);
    }

    private SessionAuthResult buildSessionResult(
        Users user,
        SessionGrant session
    ) {

        UserDetails userDetails =
            userDetailsService.loadUserByUsername(
                user.getEmail()
            );

        @SuppressWarnings("null")
        List<String> roles = userDetails
            .getAuthorities()
            .stream()
            .map(GrantedAuthority::getAuthority)
            .map(role -> role.replaceFirst("^ROLE_", ""))
            .toList();

        Map<String, Object> claims = new HashMap<>();

        claims.put("username", user.getNom());
        claims.put("roles", roles);

        String token = jwtService.generateToken(
            user.getEmail(),
            claims,
            session
        );

        AuthResponse response = new AuthResponse(
            token,
            user.getId(),
            user.getEmail(),
            user.getNom(),
            user.getRoles()
        );

        return new SessionAuthResult(
            response,
            session
        );
    }

    public Optional<SessionAuthResult> refresh(
        String refreshToken
    ) {

        Optional<SessionGrant> rotated =
            authSessionService.rotate(refreshToken);

        if (rotated.isEmpty()) {
            return Optional.empty();
        }

        SessionGrant session = rotated.get();

        Optional<Users> optionalUser =
            userRepository.findById(
                Math.toIntExact(session.userId())
            );

        if (optionalUser.isEmpty()) {

            authSessionService.revokeSession(
                session.sessionId()
            );

            return Optional.empty();
        }

        Users user = optionalUser.get();

        if (
            !user.isEnabled()
            || !user.isAccountNonLocked()
            || !user.isAccountNonExpired()
            || !user.isCredentialsNonExpired()
        ) {

            authSessionService.revokeSession(
                session.sessionId()
            );

            return Optional.empty();
        }

        if (!authSessionService.isActive(
            session.sessionId(),
            session.userId()
        )) {
            return Optional.empty();
        }

        return Optional.of(
            buildSessionResult(user, session)
        );
    }

    @Transactional
    public void register(RegisterDto dto) {

        if (userRepository.existsByEmail(dto.getEmail())) {
            throw new EmailAlreadyUsedException();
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

        String token = ResetTokenUtils.generate();

        user.setVerificationToken(
            ResetTokenUtils.hash(token)
        );
        user.setVerificationTokenExpiration(
            LocalDateTime.now().plusHours(24)
        );

        userRepository.save(user);

        emailService.sendVerificationEmail(user.getEmail(), token);
    }

    @Transactional
    public void verifyAccount(String token) {

        if (
            token == null
            || token.isBlank()
            || token.length() > 255
        ) {
            throw invalidVerificationToken();
        }

        String hashedToken =
            ResetTokenUtils.hash(token);

        Users user = userRepository
            .findByVerificationTokenForUpdate(hashedToken)
            .orElseThrow(this::invalidVerificationToken);

        LocalDateTime expiration =
            user.getVerificationTokenExpiration();

        if (
            user.isVerified()
            || expiration == null
            || !expiration.isAfter(LocalDateTime.now())
        ) {
            throw invalidVerificationToken();
        }

        user.setVerified(true);
        user.setVerificationToken(null);
        user.setVerificationTokenExpiration(null);

        userRepository.save(user);
    }

    public void forgotPassword(String email) {

        String accountEmail = email
            .trim()
            .toLowerCase(Locale.ROOT);

        rateLimitService.require(
            RateLimitService.Rule.FORGOT_ACCOUNT,
            accountEmail
        );

        try {

            passwordResetRequestService.requestReset(accountEmail);

        } catch (TaskRejectedException e) {

            throw new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Service temporairement indisponible."
            );
        }
    }

    @Transactional
    public void resetPassword(PasswordResetDto dto) {

        String hashedToken =
            ResetTokenUtils.hash(dto.getToken());

        Users user = userRepository
            .findByResetTokenForUpdate(hashedToken)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Lien de réinitialisation invalide ou expiré."
                )
            );

        LocalDateTime expiration =
            user.getResetTokenExpiration();

        if (expiration == null ||
            !expiration.isAfter(LocalDateTime.now())) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Lien de réinitialisation invalide ou expiré."
            );
        }

        user.setPassword(
            passwordEncoder.encode(dto.getPassword())
        );

        user.setResetToken(null);
        user.setResetTokenExpiration(null);

        userRepository.save(user);

        authSessionService.revokeAllForUser(user.getId());

        eventPublisher.publishEvent(
            new PasswordChangedEvent(user.getEmail())
        );
    }

    public void logout(String refreshToken) {

        authSessionService.revokeByRefreshToken(
            refreshToken
        );
    }

    private ResponseStatusException invalidVerificationToken() {

        return new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Lien de confirmation invalide ou expiré."
        );
    }

}