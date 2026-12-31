package com.java.planta_criteria;

import static org.junit.jupiter.api.Assertions.*;

import com.jayway.jsonpath.JsonPath;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;

import org.junit.jupiter.api.Test;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;

import org.springframework.context.annotation.Import;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@Testcontainers
@Import(PlantaCriteriaApplicationTests.ErrorTestConfiguration.class)
class PlantaCriteriaApplicationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres =
        new PostgreSQLContainer("postgres:18-alpine");

    @LocalServerPort
    private int port;

    private static final String TEST_JWT_SECRET =
        generateJwtSecret();

    private static final String TECHNICAL_MESSAGE =
        "TEST_INTERNAL_DETAIL - Erreur SQL confidentielle";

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

    @TestConfiguration(proxyBeanMethods = false)
    static class ErrorTestConfiguration
        implements WebMvcConfigurer {

        @Override
        public void addInterceptors(
            InterceptorRegistry registry
        ) {

            registry.addInterceptor(
                new HandlerInterceptor() {

                    @Override
                    public boolean preHandle(
                        HttpServletRequest request,
                        HttpServletResponse response,
                        Object handler
                    ) {

                        if ("true".equals(
                            request.getHeader(
                                "X-Test-Internal-Error"
                            )
                        )) {

                            throw new IllegalStateException(
                                TECHNICAL_MESSAGE
                            );
                        }

                        return true;
                    }
                }
            ).addPathPatterns("/api/auth/csrf");
        }
    }

    @Test
    void erreurInterneNeDoitPasDivulguerInformationsTechniques()
        throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(
                "http://localhost:" + port
                + "/api/auth/csrf"
                + "?trace=true&message=true&errors=true"
            ))
            .header("Accept", "application/json")
            .header("X-Test-Internal-Error", "true")
            .timeout(Duration.ofSeconds(10))
            .GET()
            .build();

        try (HttpClient client = HttpClient.newHttpClient()) {

            HttpResponse<String> response = client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
            );

            assertEquals(500, response.statusCode());

            Map<String, Object> body =
                JsonPath.read(response.body(), "$");

            assertEquals(500, body.get("status"));

            assertFalse(body.containsKey("trace"));
            assertFalse(body.containsKey("exception"));
            assertFalse(body.containsKey("message"));
            assertFalse(body.containsKey("errors"));
            assertFalse(body.containsKey("path"));

            assertFalse(
                response.body().contains(TECHNICAL_MESSAGE)
            );

            assertFalse(
                response.body().contains("IllegalStateException")
            );
        }
    }

    @Test
    void accesDirectAErrorSansAuthentificationDoitEtreInterdit()
        throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(
                "http://localhost:" + port + "/error"
            ))
            .header("Accept", "application/json")
            .timeout(Duration.ofSeconds(10))
            .GET()
            .build();

        try (HttpClient client = HttpClient.newHttpClient()) {

            HttpResponse<String> response = client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
            );

            assertEquals(401, response.statusCode());
        }
    }
}