package com.java.planta_criteria.security;

import com.java.planta_criteria.critere.CritereController;
import com.java.planta_criteria.critere.CritereService;
import com.java.planta_criteria.critere.dto.CritereCreateDto;
import com.java.planta_criteria.critere.dto.CritereUpdateDto;
import com.java.planta_criteria.image.Image;
import com.java.planta_criteria.image.ImageController;
import com.java.planta_criteria.image.ImageMapper;
import com.java.planta_criteria.image.ImageService;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {
    SerieController.class,
    UserAdminController.class,
    ImageController.class,
    CritereController.class
})
@Import({
    SecurityConfig.class,
    CorsConfig.class,
    JwtService.class,
    RateLimitService.class
})
class SecurityIntegrationTest {

    @MockitoBean
    private CritereService critereService;

    @MockitoBean
    private ImageService imageService;

    @MockitoBean
    private ImageMapper imageMapper;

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

    private static final String CRITERE_JSON = """
    {
        "organe": "Feuille",
        "description": "Feuilles alternes",
        "source_id": 1,
        "plante_id": 100
    }
    """;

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

    @Test
    void imageSansAuthentificationDoitRetourner401()
        throws Exception {

        mockMvc.perform(
            get("/api/images/upload/1/content")
        )
            .andExpect(status().isUnauthorized());

        verifyNoInteractions(imageService);
    }

    @Test
    void utilisateurPeutConsulterImagesBotaniques()
        throws Exception {

        configureUser(true, "USER");

        when(imageService.getImagesPourCritere(1))
            .thenReturn(List.of());

        mockMvc.perform(
            get("/api/images/upload/critere/1")
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + validToken()
                )
        )
            .andExpect(status().isOk());

        verify(imageService).getImagesPourCritere(1);
    }

    @Test
    void utilisateurNePeutPasTeleverserImageBotanique()
        throws Exception {

        configureUser(true, "USER");

        MockMultipartFile file =
            new MockMultipartFile(
                "file",
                "image.jpg",
                "image/jpeg",
                new byte[] {1, 2, 3}
            );

        mockMvc.perform(
            multipart("/api/images/upload/critere/1")
                .file(file)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + validToken()
                )
        )
            .andExpect(status().isForbidden());

        verifyNoInteractions(imageService);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "ADMIN",
        "SUPER_ADMIN"
    })
    void administrateurPeutTeleverserImageBotanique(
        String role
    ) throws Exception {

        configureUser(true, "USER", role);

        MockMultipartFile file =
            new MockMultipartFile(
                "file",
                "image.jpg",
                "image/jpeg",
                new byte[] {1, 2, 3}
            );

        Image image = new Image();

        when(
            imageService.uploadPourCritere(
                any(MultipartFile.class),
                eq(1),
                any(Authentication.class)
            )
        ).thenReturn(image);

        mockMvc.perform(
            multipart("/api/images/upload/critere/1")
                .file(file)
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + validToken()
                )
        )
            .andExpect(status().isCreated());

        verify(imageService).uploadPourCritere(
            any(MultipartFile.class),
            eq(1),
            argThat(auth -> EMAIL.equals(auth.getName()))
        );
    }

    @Test
    void suppressionImageSansTokenDoitRetourner401()
        throws Exception {

        mockMvc.perform(
            delete("/api/images/upload/1")
        )
            .andExpect(status().isUnauthorized());

        verifyNoInteractions(imageService);
    }

    @Test
    void utilisateurPeutConsulterCriteres()
        throws Exception {

        configureUser(true, "USER");

        when(critereService.findByPlante(100, "plante"))
            .thenReturn(List.of());

        mockMvc.perform(
            get("/api/criteres/plante/100/plante")
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + validToken()
                )
        )
            .andExpect(status().isOk());

        verify(critereService)
            .findByPlante(100, "plante");
    }

    @Test
    void utilisateurNePeutPasCreerCritere()
        throws Exception {

        configureUser(true, "USER");

        mockMvc.perform(
            post("/api/criteres")
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + validToken()
                )
                .contentType(MediaType.APPLICATION_JSON)
                .content(CRITERE_JSON)
        )
            .andExpect(status().isForbidden());

        verifyNoInteractions(critereService);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "ADMIN",
        "SUPER_ADMIN"
    })
    void administrateurPeutCreerCritere(
        String role
    ) throws Exception {

        if ("SUPER_ADMIN".equals(role)) {

            configureUser(
                true,
                "USER",
                "ADMIN",
                "SUPER_ADMIN"
            );

        } else {

            configureUser(true, "USER", "ADMIN");
        }

        mockMvc.perform(
            post("/api/criteres")
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + validToken()
                )
                .contentType(MediaType.APPLICATION_JSON)
                .content(CRITERE_JSON)
        )
            .andExpect(status().isOk());

        verify(critereService).create(
            any(CritereCreateDto.class),
            eq(EMAIL)
        );
    }

    @Test
    void utilisateurNePeutPasModifierCritere()
        throws Exception {

        configureUser(true, "USER");

        mockMvc.perform(
            put("/api/criteres/1/ancien-slug")
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + validToken()
                )
                .contentType(MediaType.APPLICATION_JSON)
                .content(CRITERE_JSON)
        )
            .andExpect(status().isForbidden());

        verifyNoInteractions(critereService);
    }

    @Test
    void adminPeutModifierCritere()
        throws Exception {

        configureUser(true, "USER", "ADMIN");

        mockMvc.perform(
            put("/api/criteres/1/ancien-slug")
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + validToken()
                )
                .contentType(MediaType.APPLICATION_JSON)
                .content(CRITERE_JSON)
        )
            .andExpect(status().isOk());

        verify(critereService).update(
            eq(1),
            any(CritereUpdateDto.class),
            eq("ancien-slug")
        );
    }

    @Test
    void critereInvalideDoitRetourner400()
        throws Exception {

        configureUser(true, "USER", "ADMIN");

        String json = """
            {
                "organe": "",
                "description": "",
                "source_id": -1,
                "plante_id": null
            }
            """;

        mockMvc.perform(
            post("/api/criteres")
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + validToken()
                )
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
        )
            .andExpect(status().isBadRequest());

        verifyNoInteractions(critereService);
    }
}
