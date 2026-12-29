package com.java.planta_criteria.security.audit;

import com.java.planta_criteria.email.EmailService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.mail.MailSendException;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SecurityNotificationServiceTest {

    private EmailService emailService;

    private SecurityNotificationService service;

    private static final String RECIPIENT =
        "admin@example.com";

    @BeforeEach
    void setUp() {

        emailService = mock(EmailService.class);

        service = new SecurityNotificationService(
            emailService,
            Runnable::run,
            true,
            RECIPIENT,
            15
        );
    }

    @Test
    void notificationDoitEnvoyerUnEmail() {

        SecurityNotificationEvent event =
            SecurityNotificationEvent.ADMIN_ROLE_GRANTED;

        service.onSecurityNotification(event);

        verify(emailService).sendSecurityAlertEmail(
            RECIPIENT,
            event.description()
        );
    }

    @Test
    void notificationsIdentiquesDoiventEtreLimitees() {

        SecurityNotificationEvent event =
            SecurityNotificationEvent.JWT_INVALID;

        for (int i = 0; i < 10; i++) {

            service.onSecurityNotification(event);
        }

        verify(emailService, times(1))
            .sendSecurityAlertEmail(
                RECIPIENT,
                event.description()
            );
    }

    @Test
    void notificationsDifferentesDoiventEtreIndependantes() {

        SecurityNotificationEvent first =
            SecurityNotificationEvent.ADMIN_ROLE_GRANTED;

        SecurityNotificationEvent second =
            SecurityNotificationEvent.ADMIN_ROLE_REVOKED;

        service.onSecurityNotification(first);
        service.onSecurityNotification(second);

        verify(emailService).sendSecurityAlertEmail(
            RECIPIENT,
            first.description()
        );

        verify(emailService).sendSecurityAlertEmail(
            RECIPIENT,
            second.description()
        );

        verifyNoMoreInteractions(emailService);
    }

    @Test
    void notificationsDesactiveesNeDoiventEnvoyerAucunEmail() {

        service = new SecurityNotificationService(
            emailService,
            Runnable::run,
            false,
            "",
            15
        );

        service.onSecurityNotification(
            SecurityNotificationEvent.JWT_INVALID
        );

        verifyNoInteractions(emailService);
    }

    @Test
    void erreurSmtpNeDoitPasPropagerException() {

        SecurityNotificationEvent event =
            SecurityNotificationEvent.ACCESS_DENIED;

        doThrow(
            new MailSendException("SMTP indisponible")
        ).when(emailService).sendSecurityAlertEmail(
            RECIPIENT,
            event.description()
        );

        assertDoesNotThrow(() ->
            service.onSecurityNotification(event)
        );

        verify(emailService).sendSecurityAlertEmail(
            RECIPIENT,
            event.description()
        );
    }

    @Test
    void fileAttenteSatureeNeDoitPasPropagerException() {

        Executor rejectingExecutor = task -> {

            throw new RejectedExecutionException(
                "File d'attente saturée"
            );
        };

        service = new SecurityNotificationService(
            emailService,
            rejectingExecutor,
            true,
            RECIPIENT,
            15
        );

        assertDoesNotThrow(() ->
            service.onSecurityNotification(
                SecurityNotificationEvent.JWT_INVALID
            )
        );

        verifyNoInteractions(emailService);
    }

    @Test
    void destinataireObligatoireSiNotificationsActivees() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new SecurityNotificationService(
                emailService,
                Runnable::run,
                true,
                "",
                15
            )
        );
    }
}