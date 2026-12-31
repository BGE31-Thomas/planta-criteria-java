package com.java.planta_criteria.email;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.*;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;

import org.springframework.http.HttpStatus;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import org.springframework.web.server.ResponseStatusException;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.java.planta_criteria.auth.AuthService;
import com.java.planta_criteria.auth.dto.RegisterDto;
import com.java.planta_criteria.user.UserRepository;
import com.java.planta_criteria.user.Users;
import com.java.planta_criteria.utils.ResetTokenUtils;

@SpringBootTest
@Testcontainers
class EmailVerificationIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres =
        new PostgreSQLContainer("postgres:18-alpine");

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @MockitoBean
    private EmailService emailService;

    private static final String TEST_JWT_SECRET =
        generateJwtSecret();

    @DynamicPropertySource
    static void configureProperties(
        DynamicPropertyRegistry registry
    ) {

        registry.add(
            "jwt.secret",
            () -> TEST_JWT_SECRET
        );

        registry.add(
            "jwt.expiration",
            () -> 900_000L
        );
    }

    private static String generateJwtSecret() {

        byte[] key = new byte[64];

        new SecureRandom().nextBytes(key);

        return Base64.getEncoder().encodeToString(key);
    }

    private record Inscription(
        String email,
        String token
    ) {
    }

    private Inscription inscrireUtilisateur() {

        String suffix = UUID.randomUUID().toString();

        String email =
            "test-" + suffix + "@example.com";

        RegisterDto dto = mock(RegisterDto.class);

        when(dto.getEmail())
            .thenReturn(email);

        when(dto.getUsername())
            .thenReturn("test-" + suffix);

        when(dto.getPassword())
            .thenReturn("MotDePasseTest!2026");

        authService.register(dto);

        ArgumentCaptor<String> tokenCaptor =
            ArgumentCaptor.forClass(String.class);

        verify(emailService).sendVerificationEmail(
            eq(email),
            tokenCaptor.capture()
        );

        return new Inscription(
            email,
            tokenCaptor.getValue()
        );
    }

    private Users relireUtilisateur(
        Inscription inscription
    ) {

        return userRepository
            .findByEmail(inscription.email())
            .orElseThrow();
    }

    private void verifierRefus(String token) {

        ResponseStatusException exception =
            assertThrows(
                ResponseStatusException.class,
                () -> authService.verifyAccount(token)
            );

        assertEquals(
            HttpStatus.BAD_REQUEST,
            exception.getStatusCode()
        );

        assertEquals(
            "Lien de confirmation invalide ou expiré.",
            exception.getReason()
        );
    }

    @Test
    void jetonNeDoitPasEtreStockeEnClair() {

        Inscription inscription =
            inscrireUtilisateur();

        Users user =
            relireUtilisateur(inscription);

        assertFalse(user.isVerified());

        assertNotNull(user.getVerificationToken());

        assertNotEquals(
            inscription.token(),
            user.getVerificationToken()
        );

        assertEquals(
            ResetTokenUtils.hash(inscription.token()),
            user.getVerificationToken()
        );

        assertEquals(
            64,
            user.getVerificationToken().length()
        );
    }

    @Test
    void jetonValideDoitActiverCompteUneSeuleFois() {

        Inscription inscription =
            inscrireUtilisateur();

        authService.verifyAccount(
            inscription.token()
        );

        Users user =
            relireUtilisateur(inscription);

        assertTrue(user.isVerified());

        assertNull(user.getVerificationToken());

        assertNull(
            user.getVerificationTokenExpiration()
        );

        // Une seconde utilisation doit échouer
        verifierRefus(inscription.token());
    }

    @Test
    void jetonExpireDoitEtreRefuse() {

        Inscription inscription =
            inscrireUtilisateur();

        Users user =
            relireUtilisateur(inscription);

        user.setVerificationTokenExpiration(
            LocalDateTime.now().minusMinutes(1)
        );

        userRepository.saveAndFlush(user);

        verifierRefus(inscription.token());

        assertFalse(
            relireUtilisateur(inscription).isVerified()
        );
    }

    @Test
    void jetonsInvalidesDoiventEtreRefuses() {

        verifierRefus(ResetTokenUtils.generate());

        verifierRefus(null);

        verifierRefus("");

        verifierRefus("   ");
    }

    @Test
    void utilisationsSimultaneesDoiventEtreBloquees()
        throws Exception {

        Inscription inscription =
            inscrireUtilisateur();

        CountDownLatch premierTraitementTermine =
            new CountDownLatch(1);

        CountDownLatch autorisationCommit =
            new CountDownLatch(1);

        CountDownLatch secondTraitementDemarre =
            new CountDownLatch(1);

        TransactionTemplate transactionTemplate =
            new TransactionTemplate(transactionManager);

        try (
            ExecutorService executor =
                Executors.newFixedThreadPool(2)
        ) {

            try {

                Future<?> premiere = executor.submit(() -> {

                    transactionTemplate.executeWithoutResult(
                        status -> {

                            authService.verifyAccount(
                                inscription.token()
                            );

                            premierTraitementTermine
                                .countDown();

                            attendre(autorisationCommit);
                        }
                    );
                });

                assertTrue(
                    premierTraitementTermine.await(
                        10,
                        TimeUnit.SECONDS
                    )
                );

                Future<Integer> seconde =
                    executor.submit(() -> {

                        secondTraitementDemarre.countDown();

                        try {

                            authService.verifyAccount(
                                inscription.token()
                            );

                            return 200;

                        } catch (
                            ResponseStatusException exception
                        ) {

                            return exception
                                .getStatusCode()
                                .value();
                        }
                    });

                assertTrue(
                    secondTraitementDemarre.await(
                        10,
                        TimeUnit.SECONDS
                    )
                );

                // La première transaction est toujours ouverte.
                // La seconde ne doit pas pouvoir terminer.

                assertThrows(
                    TimeoutException.class,
                    () -> seconde.get(
                        500,
                        TimeUnit.MILLISECONDS
                    )
                );

                // Autoriser la validation de la première transaction

                autorisationCommit.countDown();

                premiere.get(
                    10,
                    TimeUnit.SECONDS
                );

                // Le jeton ne doit plus être utilisable

                assertEquals(
                    400,
                    seconde.get(
                        10,
                        TimeUnit.SECONDS
                    ).intValue()
                );

            } finally {

                autorisationCommit.countDown();
            }
        }

        Users user =
            relireUtilisateur(inscription);

        assertTrue(user.isVerified());

        assertNull(user.getVerificationToken());

        assertNull(
            user.getVerificationTokenExpiration()
        );
    }

    private static void attendre(
        CountDownLatch latch
    ) {

        try {

            if (!latch.await(20, TimeUnit.SECONDS)) {

                throw new IllegalStateException(
                    "Délai d'attente dépassé"
                );
            }

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            throw new IllegalStateException(exception);
        }
    }
}
