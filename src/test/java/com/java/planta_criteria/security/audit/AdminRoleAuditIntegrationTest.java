package com.java.planta_criteria.security.audit;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

import org.slf4j.LoggerFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;

import org.springframework.jdbc.core.JdbcTemplate;

import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
@JdbcTest(properties = {
    "spring.flyway.enabled=false",
    "spring.sql.init.mode=never"
})
@AutoConfigureTestDatabase(
    replace = AutoConfigureTestDatabase.Replace.NONE
)
@Import({
    SecurityAuditService.class,
    SecurityAlertService.class
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AdminRoleAuditIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres =
        new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Logger logger;

    private ListAppender<ILoggingEvent> appender;

    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void setUp() {

        transactionTemplate =
            new TransactionTemplate(transactionManager);

        // Table minimale réservée aux tests
        jdbcTemplate.execute("""
            CREATE TABLE IF NOT EXISTS audit_test_role (
                id INTEGER PRIMARY KEY,
                role_name VARCHAR(32) NOT NULL
            )
            """);

        jdbcTemplate.update(
            "DELETE FROM audit_test_role"
        );

        jdbcTemplate.update("""
            INSERT INTO audit_test_role (id, role_name)
            VALUES (2, 'USER')
            """);

        // Capture des événements Logback
        logger = (Logger) LoggerFactory.getLogger(
            "SECURITY_AUDIT"
        );

        appender = new ListAppender<>();

        appender.start();

        logger.addAppender(appender);
    }

    @AfterEach
    void tearDown() {

        logger.detachAppender(appender);

        appender.stop();
    }

    private AdminRoleChangedEvent createEvent() {

        return new AdminRoleChangedEvent(
            1,
            2,
            Set.of("USER"),
            Set.of("ADMIN")
        );
    }

    private List<String> auditMessages() {

        return appender.list
            .stream()
            .map(ILoggingEvent::getFormattedMessage)
            .filter(message ->
                message.contains(
                    "event=ADMIN_ROLE_CHANGED"
                )
            )
            .toList();
    }

    private String currentRole() {

        return jdbcTemplate.queryForObject(
            """
            SELECT role_name
            FROM audit_test_role
            WHERE id = 2
            """,
            String.class
        );
    }

    @Test
    void commitDoitDeclencherJournalisation() {

        transactionTemplate.executeWithoutResult(status -> {

            jdbcTemplate.update("""
                UPDATE audit_test_role
                SET role_name = 'ADMIN'
                WHERE id = 2
                """);

            eventPublisher.publishEvent(
                createEvent()
            );

            // Aucun log avant validation
            assertTrue(
                auditMessages().isEmpty()
            );
        });

        // La transaction est maintenant validée
        assertEquals(
            "ADMIN",
            currentRole()
        );

        assertEquals(
            1,
            auditMessages().size()
        );

        String message =
            auditMessages().getFirst();

        assertTrue(
            message.contains("actorId=1")
        );

        assertTrue(
            message.contains("targetId=2")
        );

        assertTrue(
            message.contains("previousRoles=[USER]")
        );

        assertTrue(
            message.contains("newRoles=[ADMIN]")
        );

        assertTrue(
            message.contains("result=SUCCESS")
        );
    }

    @Test
    void rollbackNeDoitPasDeclencherJournalisation() {

        transactionTemplate.executeWithoutResult(status -> {

            jdbcTemplate.update("""
                UPDATE audit_test_role
                SET role_name = 'ADMIN'
                WHERE id = 2
                """);

            eventPublisher.publishEvent(
                createEvent()
            );

            // Annulation volontaire
            status.setRollbackOnly();
        });

        // La modification a été annulée
        assertEquals(
            "USER",
            currentRole()
        );

        assertTrue(
            auditMessages().isEmpty()
        );
    }

    @Test
    void evenementSansTransactionDoitEtreIgnore() {

        eventPublisher.publishEvent(
            createEvent()
        );

        assertTrue(
            auditMessages().isEmpty()
        );
    }
}
