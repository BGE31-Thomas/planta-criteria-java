package com.java.planta_criteria.security.audit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.java.planta_criteria.security.audit.SecurityAlertService.RequestEvent;

class SecurityAlertServiceTest {

    private SecurityAlertService service;

    private AtomicLong ticker;

    @BeforeEach
    void setUp() {

        ticker = new AtomicLong();

        service = new SecurityAlertService(
            5,
            15,
            Duration.ofMinutes(10),
            ticker::get
        );
    }

    @Test
    void aucuneAlerteAvantLeSeuil() {

        for (int i = 0; i < 4; i++) {

            assertFalse(
                service.authenticationFailure(
                    "test@example.com"
                )
            );
        }
    }

    @Test
    void cinquiemeEchecDoitDeclencherUneAlerte() {

        for (int i = 0; i < 4; i++) {
            service.authenticationFailure(
                "test@example.com"
            );
        }

        assertTrue(
            service.authenticationFailure(
                "test@example.com"
            )
        );
    }

    @Test
    void neDoitPasRepeterLesAlertes() {

        for (int i = 0; i < 4; i++) {
            service.authenticationFailure(
                "test@example.com"
            );
        }

        assertTrue(
            service.authenticationFailure(
                "test@example.com"
            )
        );

        assertFalse(
            service.authenticationFailure(
                "test@example.com"
            )
        );

        assertFalse(
            service.authenticationFailure(
                "test@example.com"
            )
        );
    }

    @Test
    void comptesDifferentsDoiventEtreIndependants() {

        for (int i = 0; i < 4; i++) {
            service.authenticationFailure(
                "user1@example.com"
            );
        }

        assertFalse(
            service.authenticationFailure(
                "user2@example.com"
            )
        );

        assertTrue(
            service.authenticationFailure(
                "user1@example.com"
            )
        );
    }

    @Test
    void quinziemeEchecIpDoitDeclencherUneAlerte() {

        for (int i = 0; i < 14; i++) {

            assertFalse(
                service.authenticationFailureIp(
                    "127.0.0.1"
                )
            );
        }

        assertTrue(
            service.authenticationFailureIp(
                "127.0.0.1"
            )
        );
    }

    @Test
    void compteurDoitExpirer() {

        for (int i = 0; i < 4; i++) {
            service.authenticationFailure(
                "test@example.com"
            );
        }

        ticker.addAndGet(
            Duration.ofMinutes(11).toNanos()
        );

        assertFalse(
            service.authenticationFailure(
                "test@example.com"
            )
        );
    }

    @Test
    void emailDoitEtreNormalise() {

        for (int i = 0; i < 4; i++) {
            service.authenticationFailure(
                "TEST@example.com"
            );
        }

        assertTrue(
            service.authenticationFailure(
                "test@example.com"
            )
        );
    }

    @Test
    void identifiantInvalideDoitEtreIgnore() {

        assertFalse(
            service.authenticationFailure(null)
        );

        assertFalse(
            service.authenticationFailure("")
        );

        assertFalse(
            service.authenticationFailureIp(null)
        );
    }

    @Test
    void dixiemeJwtInvalideDoitDeclencherUneAlerte() {

        for (int i = 0; i < 9; i++) {

            assertFalse(
                service.suspiciousRequest(
                    RequestEvent.JWT_INVALID,
                    "127.0.0.1"
                )
            );
        }

        assertTrue(
            service.suspiciousRequest(
                RequestEvent.JWT_INVALID,
                "127.0.0.1"
            )
        );

        assertFalse(
            service.suspiciousRequest(
                RequestEvent.JWT_INVALID,
                "127.0.0.1"
            )
        );
    }

    @Test
    void typesEvenementsDoiventEtreIndependants() {

        for (int i = 0; i < 9; i++) {

            service.suspiciousRequest(
                RequestEvent.JWT_INVALID,
                "127.0.0.1"
            );
        }

        assertFalse(
            service.suspiciousRequest(
                RequestEvent.ACCESS_DENIED,
                "127.0.0.1"
            )
        );

        assertTrue(
            service.suspiciousRequest(
                RequestEvent.JWT_INVALID,
                "127.0.0.1"
            )
        );
    }

    @Test
    void compteurRequetesDoitExpirer() {

        for (int i = 0; i < 9; i++) {

            service.suspiciousRequest(
                RequestEvent.RATE_LIMIT_EXCEEDED,
                "127.0.0.1"
            );
        }

        ticker.addAndGet(
            Duration.ofMinutes(6).toNanos()
        );

        assertFalse(
            service.suspiciousRequest(
                RequestEvent.RATE_LIMIT_EXCEEDED,
                "127.0.0.1"
            )
        );
    }

    @Test
    void tousLesTypesEvenementsDoiventDeclencherUneAlerte() {

        for (RequestEvent event : RequestEvent.values()) {

            for (int i = 0; i < 9; i++) {

                assertFalse(
                    service.suspiciousRequest(
                        event,
                        "127.0.0.1"
                    )
                );
            }

            assertTrue(
                service.suspiciousRequest(
                    event,
                    "127.0.0.1"
                )
            );

            assertFalse(
                service.suspiciousRequest(
                    event,
                    "127.0.0.1"
                )
            );
        }
    }

    @Test
    void seuilAuthentificationDoitPublierUneNotification() {

        ApplicationEventPublisher publisher =
            mock(ApplicationEventPublisher.class);

        service = new SecurityAlertService(
            5,
            15,
            Duration.ofMinutes(10),
            10,
            Duration.ofMinutes(5),
            ticker::get,
            publisher
        );

        for (int i = 0; i < 4; i++) {

            service.authenticationFailure(
                "test@example.com"
            );
        }

        verifyNoInteractions(publisher);

        // Cinquième échec
        assertTrue(
            service.authenticationFailure(
                "test@example.com"
            )
        );

        // Sixième échec : aucune nouvelle notification
        assertFalse(
            service.authenticationFailure(
                "test@example.com"
            )
        );

        verify(publisher, times(1)).publishEvent(
            SecurityNotificationEvent
                .AUTHENTICATION_FAILURE_ACCOUNT
        );
    }
}