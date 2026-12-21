package com.java.planta_criteria.security.session;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class AuthSessionService {

    private static final SecureRandom RANDOM =
        new SecureRandom();

    private static final Pattern TOKEN_PATTERN =
        Pattern.compile("[A-Za-z0-9_-]{43}");

    private final JdbcTemplate jdbcTemplate;

    private final long sessionHours;

    public AuthSessionService(
        JdbcTemplate jdbcTemplate,
        @Value("${app.auth.session-hours:10}")
        long sessionHours
    ) {

        if (sessionHours <= 0) {
            throw new IllegalArgumentException(
                "La durée de session doit être positive."
            );
        }

        this.jdbcTemplate = jdbcTemplate;
        this.sessionHours = sessionHours;
    }

    private record SessionRow(
        UUID id,
        long userId,
        OffsetDateTime expiresAt,
        OffsetDateTime revokedAt
    ) {}

    private OffsetDateTime now() {

        return OffsetDateTime
            .now(ZoneOffset.UTC)
            .truncatedTo(ChronoUnit.MICROS);
    }

    // Génération d'un token aléatoire de 256 bits

    private String generateToken() {

        byte[] bytes = new byte[32];

        RANDOM.nextBytes(bytes);

        return Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(bytes);
    }

    // Calcul de l'empreinte SHA-256

    private String hashToken(String token) {

        try {

            MessageDigest digest =
                MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                token.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException e) {

            throw new IllegalStateException(
                "SHA-256 indisponible.",
                e
            );
        }
    }

    private boolean isValidTokenFormat(String token) {

        return token != null
            && token.length() == 43
            && TOKEN_PATTERN.matcher(token).matches();
    }

    // Création d'un Refresh Token

    private void saveRefreshToken(
        UUID sessionId,
        String token,
        OffsetDateTime createdAt
    ) {

        jdbcTemplate.update("""
            INSERT INTO auth_refresh_token (
                token_hash,
                session_id,
                created_at
            )
            VALUES (?, ?, ?)
            """,
            hashToken(token),
            sessionId,
            createdAt
        );
    }

    // Création d'une nouvelle session

    @Transactional
    public SessionGrant createSession(long userId) {

        UUID sessionId = UUID.randomUUID();

        OffsetDateTime createdAt = now();

        OffsetDateTime expiresAt =
            createdAt.plusHours(sessionHours);

        jdbcTemplate.update("""
            INSERT INTO auth_session (
                id,
                user_id,
                created_at,
                expires_at
            )
            VALUES (?, ?, ?, ?)
            """,
            sessionId,
            userId,
            createdAt,
            expiresAt
        );

        String refreshToken = generateToken();

        saveRefreshToken(
            sessionId,
            refreshToken,
            createdAt
        );

        return new SessionGrant(
            sessionId,
            userId,
            expiresAt,
            refreshToken
        );
    }

    // Verrouillage d'une session

    private Optional<SessionRow> lockSession(
        UUID sessionId
    ) {

        List<SessionRow> sessions = jdbcTemplate.query("""
            SELECT
                id,
                user_id,
                expires_at,
                revoked_at
            FROM auth_session
            WHERE id = ?
            FOR UPDATE
            """,
            (rs, rowNum) -> new SessionRow(
                rs.getObject("id", UUID.class),
                rs.getLong("user_id"),
                rs.getObject(
                    "expires_at",
                    OffsetDateTime.class
                ),
                rs.getObject(
                    "revoked_at",
                    OffsetDateTime.class
                )
            ),
            sessionId
        );

        return sessions.stream().findFirst();
    }

    // Rotation du Refresh Token

    @Transactional(
        propagation = Propagation.REQUIRES_NEW,
        isolation = Isolation.READ_COMMITTED
    )
    public Optional<SessionGrant> rotate(
        String refreshToken
    ) {

        if (!isValidTokenFormat(refreshToken)) {
            return Optional.empty();
        }

        String tokenHash = hashToken(refreshToken);

        // Identifier la session liée au token

        List<UUID> sessionIds = jdbcTemplate.query("""
            SELECT session_id
            FROM auth_refresh_token
            WHERE token_hash = ?
            """,
            (rs, rowNum) ->
                rs.getObject("session_id", UUID.class),
            tokenHash
        );

        if (sessionIds.isEmpty()) {
            return Optional.empty();
        }

        UUID sessionId = sessionIds.getFirst();

        Optional<SessionRow> lockedSession =
            lockSession(sessionId);

        if (lockedSession.isEmpty()) {
            return Optional.empty();
        }

        SessionRow session = lockedSession.get();

        OffsetDateTime currentTime = now();

        // Session révoquée ou expirée

        if (
            session.revokedAt() != null
            || !session.expiresAt().isAfter(currentTime)
        ) {
            return Optional.empty();
        }

        // Vérifier l'état du token après verrouillage

        List<Boolean> usedTokens = jdbcTemplate.query("""
            SELECT used_at IS NOT NULL AS used
            FROM auth_refresh_token
            WHERE token_hash = ?
            """,
            (rs, rowNum) -> rs.getBoolean("used"),
            tokenHash
        );

        if (usedTokens.isEmpty()) {
            return Optional.empty();
        }

        // Détection de réutilisation

        if (usedTokens.getFirst()) {

            revokeSession(sessionId);

            return Optional.empty();
        }

        // Invalider le token précédent

        int updatedRows = jdbcTemplate.update("""
            UPDATE auth_refresh_token
            SET used_at = ?
            WHERE token_hash = ?
              AND used_at IS NULL
            """,
            currentTime,
            tokenHash
        );

        if (updatedRows != 1) {

            throw new IllegalStateException(
                "Impossible de renouveler la session."
            );
        }

        // Générer et enregistrer le nouveau token

        String newRefreshToken = generateToken();

        saveRefreshToken(
            sessionId,
            newRefreshToken,
            currentTime
        );

        return Optional.of(
            new SessionGrant(
                sessionId,
                session.userId(),
                session.expiresAt(),
                newRefreshToken
            )
        );
    }

    // Révocation d'une session

    @Transactional
    public void revokeSession(UUID sessionId) {

        jdbcTemplate.update("""
            UPDATE auth_session
            SET revoked_at = ?
            WHERE id = ?
              AND revoked_at IS NULL
            """,
            now(),
            sessionId
        );
    }

    // Révocation à partir d'un Refresh Token

    @Transactional
    public void revokeByRefreshToken(String refreshToken) {

        if (!isValidTokenFormat(refreshToken)) {
            return;
        }

        jdbcTemplate.update("""
            UPDATE auth_session
            SET revoked_at = ?
            WHERE revoked_at IS NULL
              AND id = (
                  SELECT session_id
                  FROM auth_refresh_token
                  WHERE token_hash = ?
              )
            """,
            now(),
            hashToken(refreshToken)
        );
    }

    // Révocation de toutes les sessions d'un utilisateur

    @Transactional
    public void revokeAllForUser(long userId) {

        jdbcTemplate.update("""
            UPDATE auth_session
            SET revoked_at = ?
            WHERE user_id = ?
              AND revoked_at IS NULL
            """,
            now(),
            userId
        );
    }

    // Vérification d'une session

    public boolean isActive(
        UUID sessionId,
        long userId
    ) {

        Boolean active = jdbcTemplate.queryForObject("""
            SELECT EXISTS (
                SELECT 1
                FROM auth_session
                WHERE id = ?
                  AND user_id = ?
                  AND revoked_at IS NULL
                  AND expires_at > CURRENT_TIMESTAMP
            )
            """,
            Boolean.class,
            sessionId,
            userId
        );

        return Boolean.TRUE.equals(active);
    }

    // Suppression des sessions expirées

    @Transactional
    public int purgeExpiredSessions() {

        return jdbcTemplate.update("""
            DELETE FROM auth_session
            WHERE expires_at <= CURRENT_TIMESTAMP
            """);
    }

    public boolean isActiveForEmail(
        UUID sessionId,
        String email
    ) {

        Boolean active = jdbcTemplate.queryForObject("""
            SELECT EXISTS (
                SELECT 1
                FROM auth_session s
                JOIN users u ON u.id = s.user_id
                WHERE s.id = ?
                AND u.email = ?
                AND s.revoked_at IS NULL
                AND s.expires_at > CURRENT_TIMESTAMP
            )
            """,
            Boolean.class,
            sessionId,
            email
        );

        return Boolean.TRUE.equals(active);
    }
}
