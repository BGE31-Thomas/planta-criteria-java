package com.java.planta_criteria.source;

import java.security.SecureRandom;
import java.util.Base64;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import org.hibernate.exception.ConstraintViolationException;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers
@Transactional
class SourceRepositoryIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres =
        new PostgreSQLContainer("postgres:18-alpine");

    @Autowired
    private SourceRepository sourceRepository;

    private static final String TEST_JWT_SECRET =
        generateJwtSecret();

    private static String generateJwtSecret() {

        byte[] key = new byte[64];

        new SecureRandom().nextBytes(key);

        return Base64.getEncoder()
            .encodeToString(key);
    }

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

        registry.add(
            "spring.flyway.url",
            postgres::getJdbcUrl
        );

        registry.add(
            "spring.flyway.user",
            postgres::getUsername
        );

        registry.add(
            "spring.flyway.password",
            postgres::getPassword
        );
    }

    private Source createSource(
        String titre,
        String auteur,
        Integer annee
    ) {

        Source source = new Source();

        source.setTitre(titre);
        source.setAuteur(auteur);
        source.setAnnee(annee);

        return sourceRepository.saveAndFlush(source);
    }

    @Test
    void rechercheDoublonDoitIgnorerCasseEtEspaces() {

        createSource(
            "Flore botanique de test",
            "Auteur test",
            2014
        );

        long count = sourceRepository.countDuplicates(
            "  FLORE BOTANIQUE DE TEST  ",
            "  AUTEUR TEST  ",
            2014
        );

        assertEquals(1L, count);
    }

    @Test
    void sourceNeDoitPasEtreSonPropreDoublon() {

        Source source = createSource(
            "Flore botanique de test",
            "Auteur test",
            2014
        );

        long count =
            sourceRepository.countDuplicatesExcludingId(
                source.getTitre(),
                source.getAuteur(),
                source.getAnnee(),
                source.getId()
            );

        assertEquals(0L, count);
    }

    @Test
    void editionsDifferentesDoiventEtreAutorisees() {

        Source premiereEdition = createSource(
            "Flore botanique de test",
            "Auteur test",
            2014
        );

        Source secondeEdition = createSource(
            "Flore botanique de test",
            "Auteur test",
            2025
        );

        assertNotNull(premiereEdition.getId());
        assertNotNull(secondeEdition.getId());

        assertNotEquals(
            premiereEdition.getId(),
            secondeEdition.getId()
        );
    }

    @Test
    void indexUniqueDoitInterdireDoublon() {

        createSource(
            "Flore botanique de test",
            "Auteur test",
            2014
        );

        DataIntegrityViolationException exception =
            assertThrows(
                DataIntegrityViolationException.class,
                () -> createSource(
                    "  FLORE BOTANIQUE DE TEST ",
                    "AUTEUR TEST",
                    2014
                )
            );

        Throwable cause = exception;

        while (cause != null) {

            if (
                cause instanceof ConstraintViolationException
                    violation
            ) {

                assertEquals(
                    "uq_source_titre_auteur_annee",
                    violation.getConstraintName()
                );

                return;
            }

            cause = cause.getCause();
        }

        fail("Violation de l'index unique non identifiée.");
    }
}
