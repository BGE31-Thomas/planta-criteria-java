package com.java.planta_criteria.security.session;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
@JdbcTest(properties = {
    "spring.flyway.enabled=false",
    "spring.sql.init.mode=never",
    "app.auth.session-hours=10"
})
@AutoConfigureTestDatabase(
    replace = AutoConfigureTestDatabase.Replace.NONE
)
@Import(AuthSessionService.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AuthSessionServiceTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres =
        new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private AuthSessionService service;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DataSource dataSource;

    @BeforeAll
    void initializeDatabase() {

        // Table minimale réservée aux tests
        jdbcTemplate.execute("""
            CREATE TABLE users (
                id BIGINT PRIMARY KEY
            )
            """);

        jdbcTemplate.update(
            "INSERT INTO users (id) VALUES (1), (2)"
        );

        // Adapter le numéro de migration

        ResourceDatabasePopulator populator =
            new ResourceDatabasePopulator(
                new ClassPathResource(
                    "db/migration/V4__create_auth_session.sql"
                )
            );

        populator.execute(dataSource);
    }

    @Test
    void creationSession() {

        SessionGrant session =
            service.createSession(1L);

        assertNotNull(session.sessionId());

        assertEquals(
            43,
            session.refreshToken().length()
        );

        assertTrue(
            service.isActive(
                session.sessionId(),
                1L
            )
        );
    }

    @Test
    void tokenNeDoitPasEtreStockeEnClair() {

        SessionGrant session =
            service.createSession(1L);

        String storedHash =
            jdbcTemplate.queryForObject("""
                SELECT token_hash
                FROM auth_refresh_token
                WHERE session_id = ?
                """,
                String.class,
                session.sessionId()
            );

        assertNotEquals(
            session.refreshToken(),
            storedHash
        );

        assertEquals(
            64,
            storedHash.length()
        );
    }

    @Test
    void rotationDuRefreshToken() {

        SessionGrant first =
            service.createSession(1L);

        SessionGrant second = service.rotate(
            first.refreshToken()
        ).orElseThrow();

        assertNotEquals(
            first.refreshToken(),
            second.refreshToken()
        );

        assertEquals(
            first.sessionId(),
            second.sessionId()
        );

        assertEquals(
            first.expiresAt(),
            second.expiresAt()
        );
    }

    @Test
    void reutilisationTokenDoitRevoquerSession() {

        SessionGrant first =
            service.createSession(1L);

        SessionGrant second = service.rotate(
            first.refreshToken()
        ).orElseThrow();

        assertTrue(
            service.rotate(
                first.refreshToken()
            ).isEmpty()
        );

        assertFalse(
            service.isActive(
                first.sessionId(),
                1L
            )
        );

        assertTrue(
            service.rotate(
                second.refreshToken()
            ).isEmpty()
        );
    }

    @Test
    void deconnexionDoitRevoquerSession() {

        SessionGrant session =
            service.createSession(1L);

        service.revokeByRefreshToken(
            session.refreshToken()
        );

        assertFalse(
            service.isActive(
                session.sessionId(),
                1L
            )
        );
    }

    @Test
    void sessionExpireeDoitEtreRefusee() {

        SessionGrant session =
            service.createSession(1L);

        jdbcTemplate.update("""
            UPDATE auth_session
            SET created_at =
                CURRENT_TIMESTAMP - INTERVAL '11 hours',
                expires_at =
                CURRENT_TIMESTAMP - INTERVAL '1 hour'
            WHERE id = ?
            """,
            session.sessionId()
        );

        assertTrue(
            service.rotate(
                session.refreshToken()
            ).isEmpty()
        );
    }

    @Test
    void revocationToutesSessionsUtilisateur() {

        SessionGrant first =
            service.createSession(1L);

        SessionGrant second =
            service.createSession(1L);

        SessionGrant other =
            service.createSession(2L);

        service.revokeAllForUser(1L);

        assertFalse(
            service.isActive(first.sessionId(), 1L)
        );

        assertFalse(
            service.isActive(second.sessionId(), 1L)
        );

        assertTrue(
            service.isActive(other.sessionId(), 2L)
        );
    }

    @Test
    void sessionAppartientAuBonUtilisateur() {

        SessionGrant session =
            service.createSession(1L);

        assertFalse(
            service.isActive(
                session.sessionId(),
                2L
            )
        );
    }
}
