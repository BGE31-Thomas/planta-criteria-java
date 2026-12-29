package com.java.planta_criteria.security;

import com.java.planta_criteria.security.audit.SecurityAuditService;
import com.java.planta_criteria.security.ratelimit.RateLimitService;
import com.java.planta_criteria.security.session.AuthSessionService;
import com.java.planta_criteria.serie.SerieController;
import com.java.planta_criteria.serie.SerieService;
import com.java.planta_criteria.user.CustomUserDetailsService;
import com.java.planta_criteria.user.UserAdminController;
import com.java.planta_criteria.user.UserAdminService;

// Importer UserAdminController et UserAdminService
// depuis leurs packages respectifs.

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Encoders;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {
    SerieController.class,
    UserAdminController.class
})
@Import({
    SecurityConfig.class,
    CorsConfig.class,
    JwtService.class,
    RateLimitService.class
})
class SecurityIntegrationTest {

    @MockitoBean
    private SecurityAuditService securityAuditService;

    private static final String EMAIL =
        "utilisateur@example.com";

    private static final SecretKey KEY =
        Jwts.SIG.HS512.key().build();

    @MockitoBean
    private AuthSessionService authSessionService;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CustomUserDetailsService userDetailsService;

    @MockitoBean
    private SerieService serieService;

    @MockitoBean
    private UserAdminService userAdminService;

    private static final UUID SESSION_ID =
        UUID.randomUUID();

    @BeforeEach
    void configureSession() {

        when(
            authSessionService.isActiveForEmail(
                SESSION_ID,
                EMAIL
            )
        ).thenReturn(true);
    }

    @DynamicPropertySource
    static void configureProperties(
        DynamicPropertyRegistry registry
    ) {

        registry.add(
            "jwt.secret",
            () -> Encoders.BASE64.encode(KEY.getEncoded())
        );

        registry.add(
            "jwt.expiration",
            () -> 36000000L
        );

        registry.add(
            "app.frontend-url",
            () -> "http://localhost:4200"
        );
    }

    private String generateToken(
        SecretKey key,
        Instant expiration
    ) {
        
        return Jwts.builder()
            .subject(EMAIL)
            .expiration(Date.from(expiration))
            .signWith(key)
            .claim("sid", SESSION_ID.toString())
            .compact();
    }

    private String validToken() {

        return generateToken(
            KEY,
            Instant.now().plusSeconds(300)
        );
    }

    private void configureUser(
        boolean enabled,
        String... roles
    ) {

        when(userDetailsService.loadUserByUsername(EMAIL))
            .thenReturn(
                User.withUsername(EMAIL)
                    .password("unused")
                    .roles(roles)
                    .disabled(!enabled)
                    .build()
            );
    }

    @Test
    void requeteSansTokenDoitRetourner401()
        throws Exception {

        mockMvc.perform(
            get("/api/series/user")
        )
            .andExpect(status().isUnauthorized())
            .andExpect(header().string(
                HttpHeaders.WWW_AUTHENTICATE,
                "Bearer"
            ));

        verifyNoInteractions(serieService);
    }

    @Test
    void tokenMalformeDoitRetourner401()
        throws Exception {

        mockMvc.perform(
            get("/api/series/user")
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer token-invalide"
                )
        )
            .andExpect(status().isUnauthorized());

        verifyNoInteractions(serieService);
    }

    @Test
    void tokenExpireDoitRetourner401()
        throws Exception {

        String token = generateToken(
            KEY,
            Instant.now().minusSeconds(60)
        );

        mockMvc.perform(
            get("/api/series/user")
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + token
                )
        )
            .andExpect(status().isUnauthorized());

        verifyNoInteractions(serieService);
    }

    @Test
    void signatureInvalideDoitRetourner401()
        throws Exception {

        SecretKey otherKey =
            Jwts.SIG.HS512.key().build();

        String token = generateToken(
            otherKey,
            Instant.now().plusSeconds(300)
        );

        mockMvc.perform(
            get("/api/series/user")
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + token
                )
        )
            .andExpect(status().isUnauthorized());

        verifyNoInteractions(serieService);
    }

    @Test
    void tokenSansExpirationDoitRetourner401()
        throws Exception {

        String token = Jwts.builder()
            .subject(EMAIL)
            .signWith(KEY)
            .compact();

        mockMvc.perform(
            get("/api/series/user")
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + token
                )
        )
            .andExpect(status().isUnauthorized());
    }

    @Test
    void compteDesactiveDoitRetourner401()
        throws Exception {

        configureUser(false, "USER");

        mockMvc.perform(
            get("/api/series/user")
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + validToken()
                )
        )
            .andExpect(status().isUnauthorized());

        verifyNoInteractions(serieService);
    }

    @Test
    void compteSupprimeDoitRetourner401()
        throws Exception {

        when(userDetailsService.loadUserByUsername(EMAIL))
            .thenThrow(new UsernameNotFoundException(
                "Utilisateur introuvable"
            ));

        mockMvc.perform(
            get("/api/series/user")
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + validToken()
                )
        )
            .andExpect(status().isUnauthorized());
    }

    @Test
    void utilisateurAuthentifieDoitRetourner200()
        throws Exception {

        configureUser(true, "USER");

        mockMvc.perform(
            get("/api/series/user")
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + validToken()
                )
        )
            .andExpect(status().isOk());
    }

    @Test
    void utilisateurNePeutPasAccederAdministration()
        throws Exception {

        configureUser(true, "USER");

        mockMvc.perform(
            get("/api/admin/users")
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + validToken()
                )
        )
            .andExpect(status().isForbidden());

        verifyNoInteractions(userAdminService);
    }

    @Test
    void adminNePeutPasGererLesUtilisateurs()
        throws Exception {

        configureUser(true, "USER", "ADMIN");

        mockMvc.perform(
            get("/api/admin/users")
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + validToken()
                )
        )
            .andExpect(status().isForbidden());

        verifyNoInteractions(userAdminService);
    }

    @Test
    void superAdminPeutGererLesUtilisateurs()
        throws Exception {

        configureUser(
            true,
            "USER",
            "ADMIN",
            "SUPER_ADMIN"
        );

        mockMvc.perform(
            get("/api/admin/users")
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + validToken()
                )
        )
            .andExpect(status().isOk());
    }

    @Test
    void suppressionDuRoleDoitEtreImmediate()
        throws Exception {

        String token = validToken();

        configureUser(
            true,
            "USER",
            "ADMIN",
            "SUPER_ADMIN"
        );

        mockMvc.perform(
            get("/api/admin/users")
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + token
                )
        )
            .andExpect(status().isOk());

        // Simulation de la modification des rôles
        // en base de données

        configureUser(true, "USER");

        // Même JWT, mais droits différents

        mockMvc.perform(
            get("/api/admin/users")
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + token
                )
        )
            .andExpect(status().isForbidden());
    }

    @Test
    void origineAngularAutorisee()
        throws Exception {

        mockMvc.perform(
            options("/api/series/user")

                .header(
                    HttpHeaders.ORIGIN,
                    "http://localhost:4200"
                )

                .header(
                    HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD,
                    "GET"
                )

                .header(
                    HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS,
                    "Authorization"
                )
        )

            .andExpect(status().isOk())

            .andExpect(header().string(
                HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN,
                "http://localhost:4200"
            ));
    }

    @Test
    void origineExterneInterdite()
        throws Exception {

        mockMvc.perform(
            options("/api/series/user")

                .header(
                    HttpHeaders.ORIGIN,
                    "https://example.org"
                )

                .header(
                    HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD,
                    "GET"
                )
        )

            .andExpect(status().isForbidden())

            .andExpect(header().doesNotExist(
                HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN
            ));
    }

    @Test
    void sessionRevoqueeDoitRetourner401()
        throws Exception {

        configureUser(true, "USER");

        when(
            authSessionService.isActiveForEmail(
                SESSION_ID,
                EMAIL
            )
        ).thenReturn(false);

        mockMvc.perform(
            get("/api/series/user")
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + validToken()
                )
        )
            .andExpect(status().isUnauthorized());

        verifyNoInteractions(serieService);
    }
}
