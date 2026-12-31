package com.java.planta_criteria.security;

import com.java.planta_criteria.critere.Critere;
import com.java.planta_criteria.image.Image;
import com.java.planta_criteria.image.ImageService;
import com.java.planta_criteria.image.ImageStorageService;
import com.java.planta_criteria.observation.Observation;
import com.java.planta_criteria.observation.ObservationRepository;
import com.java.planta_criteria.observation.ObservationService;
import com.java.planta_criteria.observation_critere.ObservationCritere;
import com.java.planta_criteria.observation_critere.ObservationCritereNotFoundException;
import com.java.planta_criteria.observation_critere.ObservationCritereRepository;
import com.java.planta_criteria.observation_critere.ObservationCritereService;
import com.java.planta_criteria.observation_critere.dto.ObservationCritereCreateDto;
import com.java.planta_criteria.serie.Serie;
import com.java.planta_criteria.serie.SerieRepository;
import com.java.planta_criteria.serie.SerieService;
import com.java.planta_criteria.source.Source;
import com.java.planta_criteria.statut.Statut;
import com.java.planta_criteria.taxref.Taxref;
import com.java.planta_criteria.user.Users;
import com.java.planta_criteria.utils.DatabaseConstraintUtils;
import com.java.planta_criteria.utils.SlugUtils;
import com.java.planta_criteria.user.UserRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;

import org.springframework.jdbc.core.JdbcTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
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
    private SerieService serieService;

    @Autowired
    private ObservationService observationService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SerieRepository serieRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private ObservationRepository observationRepository;

    @Autowired
    private ObservationCritereRepository observationCritereRepository;

    @Autowired
    private ObservationCritereService observationCritereService;

    @Autowired
    private ImageService imageService;

    @MockitoBean
    private ImageStorageService imageStorageService;

    @AfterEach
    void clearAuthentication() {

        SecurityContextHolder.clearContext();
    }

    private Users administrateur;
    private Users superAdministrateur;

    private Image imageBotanique;
    private Image imageObservationA;

    private Taxref plante;

    private Critere critere;

    private Statut statutInitial;
    private Statut statutConfirme;

    private Observation observationA;
    private Observation observationB;

    private ObservationCritere observationCritereA;
    private ObservationCritere observationCritereB;

    private Users utilisateurA;
    private Users utilisateurB;

    private Serie serieA;
    private Serie serieB;

    private Image createImage(
        Users uploader,
        Critere critere,
        ObservationCritere observationCritere
    ) {

        Image image = new Image();

        image.setChemin(
            UUID.randomUUID() + ".jpg"
        );

        image.setUploadedBy(uploader);
        image.setCritere(critere);
        image.setObservationCritere(observationCritere);

        entityManager.persist(image);

        return image;
    }

    private Taxref createPlante() {

        Taxref plante = new Taxref();

        plante.setCdNom(2000000000);
        plante.setCdRef(2000000000);
        plante.setNom("Carex test");
        plante.setLbNom("Carex test");
        plante.setFamille("Cyperaceae");
        plante.setNomCompletHtml("<i>Carex test</i>");
        plante.setLbAuteur("Auteur test");

        entityManager.persist(plante);

        return plante;
    }

    private Source createSource() {

        Source source = new Source();

        source.setTitre("Flore de test");
        source.setAuteur("Auteur test");
        source.setAnnee(2026);

        entityManager.persist(source);

        return source;
    }

    private Critere createCritere(Taxref plante) {

        Critere critere = new Critere();

        critere.setOrgane("Feuille");
        critere.setDescription("Feuilles linéaires");
        critere.setPlante(plante);
        critere.setSource(createSource());
        critere.setUsers(utilisateurA);

        entityManager.persist(critere);

        return critere;
    }

    private Statut createStatut(String libelle) {

        Statut statut = new Statut();

        statut.setLibelle(libelle);

        entityManager.persist(statut);

        return statut;
    }

    private Observation createObservation(
        Serie serie,
        Taxref plante
    ) {

        Observation observation = new Observation();

        observation.setSerie(serie);
        observation.setPlante(plante);

        entityManager.persist(observation);

        return observation;
    }

    private ObservationCritere createObservationCritere(
        Observation observation,
        Critere critere,
        Statut statut
    ) {

        ObservationCritere oc =
            new ObservationCritere();

        oc.setObservation(observation);
        oc.setCritere(critere);
        oc.setStatut(statut);

        entityManager.persist(oc);

        return oc;
    }

    private Authentication authenticate(Users user) {

        Authentication authentication =
            UsernamePasswordAuthenticationToken.authenticated(
                user.getEmail(),
                null,
                user.getAuthorities()
            );

        SecurityContextHolder.getContext()
            .setAuthentication(authentication);

        return authentication;
    }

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

        plante = createPlante();

        critere = createCritere(plante);

        statutInitial =
            createStatut("Test - Non vérifié");

        statutConfirme =
            createStatut("Test - Confirmé");

        observationA = createObservation(
            serieA,
            plante
        );

        observationB = createObservation(
            serieB,
            plante
        );

        observationCritereA =
            createObservationCritere(
                observationA,
                critere,
                statutInitial
            );

        observationCritereB =
            createObservationCritere(
                observationB,
                critere,
                statutInitial
            );

        administrateur = createUser("administrateur");

        administrateur.setRoles(
            Set.of("ADMIN")
        );

        superAdministrateur =
            createUser("super-administrateur");

        superAdministrateur.setRoles(
            Set.of("SUPER_ADMIN")
        );

        imageBotanique = createImage(
            administrateur,
            critere,
            null
        );

        imageObservationA = createImage(
            utilisateurA,
            null,
            observationCritereA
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

    @Test
    void utilisateurPeutRecupererSonObservation() {

        Observation result = observationRepository
            .findByIdAndSerieUserEmail(
                observationA.getId(),
                utilisateurA.getEmail()
            )
            .orElseThrow();

        assertEquals(
            observationA.getId(),
            result.getId()
        );
    }

    @Test
    void utilisateurNePeutPasRecupererObservationEtrangere() {

        assertTrue(
            observationRepository
                .findByIdAndSerieUserEmail(
                    observationB.getId(),
                    utilisateurA.getEmail()
                )
                .isEmpty()
        );
    }

    @Test
    void utilisateurPeutRecupererSonCritereObservation() {

        ObservationCritere result =
            observationCritereRepository
                .findByIdAndObservationSerieUserEmail(
                    observationCritereA.getId(),
                    utilisateurA.getEmail()
                )
                .orElseThrow();

        assertEquals(
            observationCritereA.getId(),
            result.getId()
        );
    }

    @Test
    void utilisateurNePeutPasRecupererCritereObservationEtranger() {

        assertTrue(
            observationCritereRepository
                .findByIdAndObservationSerieUserEmail(
                    observationCritereB.getId(),
                    utilisateurA.getEmail()
                )
                .isEmpty()
        );
    }

    @Test
    void utilisateurPeutModifierStatutDeSonCritere() {

        ObservationCritereCreateDto dto =
            new ObservationCritereCreateDto(
                observationCritereA.getId(),
                critere.getId(),
                statutConfirme.getId(),
                SlugUtils.toSlug(critere.getDescription())
            );

        observationCritereService.update(
            dto,
            utilisateurA.getEmail()
        );

        entityManager.flush();
        entityManager.clear();

        ObservationCritere result =
            observationCritereRepository
                .findById(observationCritereA.getId())
                .orElseThrow();

        assertEquals(
            statutConfirme.getId(),
            result.getStatut().getId()
        );
    }

    @Test
    void utilisateurNePeutPasModifierStatutCritereEtranger() {

        ObservationCritereCreateDto dto =
            new ObservationCritereCreateDto(
                observationCritereB.getId(),
                critere.getId(),
                statutConfirme.getId(),
                SlugUtils.toSlug(critere.getDescription())
            );

        assertThrows(
            ObservationCritereNotFoundException.class,
            () -> observationCritereService.update(
                dto,
                utilisateurA.getEmail()
            )
        );

        entityManager.clear();

        ObservationCritere result =
            observationCritereRepository
                .findById(observationCritereB.getId())
                .orElseThrow();

        assertEquals(
            statutInitial.getId(),
            result.getStatut().getId()
        );
    }

    @Test
    void utilisateurPeutConsulterImageBotanique() {

        Authentication auth =
            authenticate(utilisateurA);

        Path path = Path.of(
            imageBotanique.getChemin()
        );

        when(
            imageStorageService.load(
                imageBotanique.getChemin()
            )
        ).thenReturn(path);

        assertEquals(
            path,
            imageService.loadAuthorizedImage(
                imageBotanique.getId(),
                auth
            )
        );
    }

    @Test
    void utilisateurPeutConsulterSaPropreImage() {

        Authentication auth =
            authenticate(utilisateurA);

        Path path = Path.of(
            imageObservationA.getChemin()
        );

        when(
            imageStorageService.load(
                imageObservationA.getChemin()
            )
        ).thenReturn(path);

        assertEquals(
            path,
            imageService.loadAuthorizedImage(
                imageObservationA.getId(),
                auth
            )
        );
    }

    @Test
    void superAdminPeutConsulterImagePrivee() {

        Authentication auth =
            authenticate(superAdministrateur);

        Path path = Path.of(
            imageObservationA.getChemin()
        );

        when(
            imageStorageService.load(
                imageObservationA.getChemin()
            )
        ).thenReturn(path);

        assertEquals(
            path,
            imageService.loadAuthorizedImage(
                imageObservationA.getId(),
                auth
            )
        );
    }

    @Test
    void utilisateurNePeutPasConsulterImageEtrangere() {

        Authentication auth =
            authenticate(utilisateurB);

        ResponseStatusException exception =
            assertThrows(
                ResponseStatusException.class,
                () -> imageService.loadAuthorizedImage(
                    imageObservationA.getId(),
                    auth
                )
            );

        assertEquals(
            HttpStatus.NOT_FOUND,
            exception.getStatusCode()
        );

        verifyNoInteractions(imageStorageService);
    }

    @Test
    void adminNePeutPasConsulterImagePriveeEtrangere() {

        Authentication auth =
            authenticate(administrateur);

        ResponseStatusException exception =
            assertThrows(
                ResponseStatusException.class,
                () -> imageService.loadAuthorizedImage(
                    imageObservationA.getId(),
                    auth
                )
            );

        assertEquals(
            HttpStatus.NOT_FOUND,
            exception.getStatusCode()
        );

        verifyNoInteractions(imageStorageService);
    }

    @Test
    void utilisateurNePeutPasSupprimerImageEtrangere() {

        Authentication auth =
            authenticate(utilisateurB);

        ResponseStatusException exception =
            assertThrows(
                ResponseStatusException.class,
                () -> imageService.delete(
                    imageObservationA.getId(),
                    auth
                )
            );

        assertEquals(
            HttpStatus.NOT_FOUND,
            exception.getStatusCode()
        );

        assertNotNull(
            entityManager.find(
                Image.class,
                imageObservationA.getId()
            )
        );

        verifyNoInteractions(imageStorageService);
    }

    @Test
    void baseDoitRefuserObservationEnDouble() {

        assertThrows(
            DataIntegrityViolationException.class,
            () -> jdbcTemplate.update("""
                INSERT INTO observation (
                    serie_id,
                    plante_id
                )
                VALUES (?, ?)
                """,
                serieA.getId(),
                plante.getCdNom()
            )
        );
    }

    @Test
    void baseDoitRefuserCritereObservationEnDouble() {

        assertThrows(
            DataIntegrityViolationException.class,
            () -> jdbcTemplate.update("""
                INSERT INTO observation_critere (
                    observation_id,
                    critere_id,
                    statut_id
                )
                VALUES (?, ?, ?)
                """,
                observationA.getId(),
                critere.getId(),
                statutInitial.getId()
            )
        );
    }

    @Test
    void baseDoitRefuserCheminImageEnDouble() {

        assertThrows(
            DataIntegrityViolationException.class,
            () -> jdbcTemplate.update("""
                INSERT INTO image (
                    chemin,
                    critere_id,
                    uploaded_by_id
                )
                VALUES (?, ?, ?)
                """,
                imageBotanique.getChemin(),
                critere.getId(),
                administrateur.getId()
            )
        );
    }

    @Test
    void baseDoitRefuserImageSansAssociation() {

        assertThrows(
            DataIntegrityViolationException.class,
            () -> jdbcTemplate.update("""
                INSERT INTO image (
                    chemin,
                    uploaded_by_id
                )
                VALUES (?, ?)
                """,
                UUID.randomUUID() + ".jpg",
                utilisateurA.getId()
            )
        );
    }

    @Test
    void baseDoitRefuserImageAvecDeuxAssociations() {

        assertThrows(
            DataIntegrityViolationException.class,
            () -> jdbcTemplate.update("""
                INSERT INTO image (
                    chemin,
                    critere_id,
                    observation_critere_id,
                    uploaded_by_id
                )
                VALUES (?, ?, ?, ?)
                """,
                UUID.randomUUID() + ".jpg",
                critere.getId(),
                observationCritereA.getId(),
                utilisateurA.getId()
            )
        );
    }

    @Test
    void baseDoitRefuserSerieSansProprietaire() {

        assertThrows(
            DataIntegrityViolationException.class,
            () -> jdbcTemplate.update("""
                UPDATE serie
                SET user_id = NULL
                WHERE id = ?
                """,
                serieA.getId()
            )
        );
    }

    @Test
    void ajoutObservationEnDoubleDoitRetourner409() {

        authenticate(utilisateurA);

        ResponseStatusException exception =
            assertThrows(
                ResponseStatusException.class,
                () -> serieService.addObservation(
                    serieA.getId(),
                    plante.getCdNom(),
                    utilisateurA.getEmail()
                )
            );

        assertEquals(
            HttpStatus.CONFLICT,
            exception.getStatusCode()
        );

        assertEquals(
            "Cette plante est déjà présente dans cette collection.",
            exception.getReason()
        );
    }

    @Test
    void violationUniciteObservationDoitRetourner409() {

        authenticate(utilisateurA);

        ResponseStatusException exception =
            assertThrows(
                ResponseStatusException.class,
                () -> observationService.createWithCriteresSerie(
                    serieA.getId(),
                    plante.getCdNom(),
                    utilisateurA.getEmail()
                )
            );

        assertEquals(
            HttpStatus.CONFLICT,
            exception.getStatusCode()
        );
    }

    @Test
    void ajoutCritereObservationEnDoubleDoitRetourner409() {

        authenticate(utilisateurA);

        ObservationCritereCreateDto dto =
            new ObservationCritereCreateDto(
                observationA.getId(),
                critere.getId(),
                statutInitial.getId(),
                SlugUtils.toSlug(critere.getDescription())
            );

        ResponseStatusException exception =
            assertThrows(
                ResponseStatusException.class,
                () -> observationCritereService.create(
                    dto,
                    utilisateurA.getEmail()
                )
            );

        assertEquals(
            HttpStatus.CONFLICT,
            exception.getStatusCode()
        );

        assertEquals(
            "Ce critère est déjà présent dans cette observation.",
            exception.getReason()
        );
    }

    private void assertSuppressionInterdite(
        Class<?> entityClass,
        Integer id,
        String constraint
    ) {

        PersistenceException exception =
            assertThrows(
                PersistenceException.class,
                () -> {

                    Object entity = entityManager.find(
                        entityClass,
                        id
                    );

                    assertNotNull(entity);

                    entityManager.remove(entity);
                    entityManager.flush();
                }
            );

        assertTrue(
            DatabaseConstraintUtils.matches(
                exception,
                constraint
            )
        );
    }

    @Test
    void suppressionStatutUtiliseDoitEtreInterdite() {

        assertSuppressionInterdite(
            Statut.class,
            statutInitial.getId(),
            "fk_ddb89a87f6203804"
        );
    }

    @Test
    void suppressionCritereObservationAvecImageDoitEtreInterdite() {

        assertSuppressionInterdite(
            ObservationCritere.class,
            observationCritereA.getId(),
            "fk_c53d045fcc2f91c6"
        );
    }

    @Test
    void suppressionObservationAvecCriteresDoitEtreInterdite() {

        assertSuppressionInterdite(
            Observation.class,
            observationA.getId(),
            "fk_ddb89a871409dd88"
        );
    }

    @Test
    void suppressionSerieAvecObservationsDoitEtreInterdite() {

        assertSuppressionInterdite(
            Serie.class,
            serieA.getId(),
            "fk_c576dbe0d94388bd"
        );
    }

    @Test
    void suppressionUtilisateurAvecCollectionDoitEtreInterdite() {

        assertSuppressionInterdite(
            Users.class,
            utilisateurB.getId(),
            "fk_serie_user"
        );
    }
}