package com.java.planta_criteria;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.security.SecureRandom;
import java.util.Base64;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
@Testcontainers
class PlantaCriteriaApplicationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres =
        new PostgreSQLContainer("postgres:17-alpine");

    private static final String TEST_JWT_SECRET =
        generateJwtSecret();

    private static String generateJwtSecret() {

        byte[] key = new byte[64];

        new SecureRandom().nextBytes(key);

        return Base64.getEncoder().encodeToString(key);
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
	}

    @Test
    void contextLoads() {
    }
}
