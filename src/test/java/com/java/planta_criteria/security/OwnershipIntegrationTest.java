package com.java.planta_criteria.security;

import com.java.planta_criteria.serie.Serie;
import com.java.planta_criteria.serie.SerieRepository;
import com.java.planta_criteria.user.Users;
import com.java.planta_criteria.user.UserRepository;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@SpringBootTest
@Testcontainers
@Transactional
class OwnershipIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres =
        new PostgreSQLContainer("postgres:18-alpine");

    private static final String TEST_JWT_SECRET =
        generateJwtSecret();

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SerieRepository serieRepository;

    @Autowired
    private EntityManager entityManager;

    private Users utilisateurA;
    private Users utilisateurB;

    private Serie serieA;
    private Serie serieB;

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

    @BeforeEach
    void setUp() {

        utilisateurA = createUser("utilisateur-a");
        utilisateurB = createUser("utilisateur-b");

        serieA = createSerie(
            "Collection A",
            utilisateurA
        );

        serieB = createSerie(
            "Collection B",
            utilisateurB
        );

        entityManager.flush();
        entityManager.clear();
    }

    private Users createUser(String prefix) {

        String identifier =
            prefix + "-" + UUID.randomUUID();

        Users user = new Users();

        user.setEmail(identifier + "@example.com");
        user.setUsername(identifier);
        user.setPassword("mot-de-passe-factice-de-test");
        user.setVerified(true);
        user.setRoles(Set.of("USER"));

        return userRepository.saveAndFlush(user);
    }

    private Serie createSerie(
        String intitule,
        Users user
    ) {

        Serie serie = new Serie();

        serie.setIntitule(intitule);
        serie.setLieu("Pessac");
        serie.setDate(LocalDate.of(2026, 6, 15));
        serie.setUser(user);

        return serieRepository.saveAndFlush(serie);
    }

    @Test
    void utilisateurPeutRecupererSaCollection() {

        Serie result = serieRepository
            .findByIdAndUserEmail(
                serieA.getId(),
                utilisateurA.getEmail()
            )
            .orElseThrow();

        assertEquals(
            serieA.getId(),
            result.getId()
        );
    }

    @Test
    void utilisateurNePeutPasRecupererCollectionEtrangere() {

        assertTrue(
            serieRepository.findByIdAndUserEmail(
                serieB.getId(),
                utilisateurA.getEmail()
            ).isEmpty()
        );

        assertTrue(
            serieRepository.findByIdAndUserEmail(
                serieA.getId(),
                utilisateurB.getEmail()
            ).isEmpty()
        );
    }

    @Test
    void utilisateurNeRecupereQueSesCollections() {

        List<Serie> result =
            serieRepository.findAllByUserEmail(
                utilisateurA.getEmail()
            );

        assertEquals(1, result.size());

        assertEquals(
            serieA.getId(),
            result.getFirst().getId()
        );
    }

    @Test
    void collectionInexistanteDoitRetournerOptionalVide() {

        assertTrue(
            serieRepository.findByIdAndUserEmail(
                -1,
                utilisateurA.getEmail()
            ).isEmpty()
        );
    }
}