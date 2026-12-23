package com.java.planta_criteria.security.ratelimit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.java.planta_criteria.security.ratelimit.RateLimitService.Rule.*;
import static org.junit.jupiter.api.Assertions.*;

class RateLimitServiceTest {

    private RateLimitService service;

    @BeforeEach
    void setUp() {
        service = new RateLimitService();
    }

    @Test
    void cinqTentativesDoiventEtreAutorisees() {

        for (int i = 0; i < 5; i++) {

            assertEquals(
                0L,
                service.consume(LOGIN_IP, "127.0.0.1")
            );
        }
    }

    @Test
    void sixiemeTentativeDoitEtreBloquee() {

        for (int i = 0; i < 5; i++) {
            service.consume(LOGIN_IP, "127.0.0.1");
        }

        assertTrue(
            service.consume(LOGIN_IP, "127.0.0.1") > 0
        );
    }

    @Test
    void adressesIpDoiventEtreIndependantes() {

        for (int i = 0; i < 5; i++) {
            service.consume(LOGIN_IP, "192.0.2.1");
        }

        assertTrue(
            service.consume(LOGIN_IP, "192.0.2.1") > 0
        );

        assertEquals(
            0L,
            service.consume(LOGIN_IP, "192.0.2.2")
        );
    }

    @Test
    void onzeTentativesSurUnCompteDoiventEtreRefusees() {

        String email = "test@example.com";

        for (int i = 0; i < 10; i++) {
            service.require(LOGIN_ACCOUNT, email);
        }

        assertThrows(
            RateLimitExceededException.class,
            () -> service.require(LOGIN_ACCOUNT, email)
        );
    }

    @Test
    void limitesConnexionEtInscriptionIndependantes() {

        String ip = "127.0.0.1";

        for (int i = 0; i < 5; i++) {
            service.consume(LOGIN_IP, ip);
        }

        assertEquals(
            0L,
            service.consume(REGISTER_IP, ip)
        );
    }
}
