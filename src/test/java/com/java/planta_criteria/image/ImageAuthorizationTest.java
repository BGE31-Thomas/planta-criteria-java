package com.java.planta_criteria.image;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import org.springframework.security.access.AccessDeniedException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import com.java.planta_criteria.critere.Critere;
import com.java.planta_criteria.critere.CritereRepository;
import com.java.planta_criteria.observation_critere.ObservationCritere;
import com.java.planta_criteria.observation_critere.ObservationCritereRepository;
import com.java.planta_criteria.user.UserRepository;
import com.java.planta_criteria.user.Users;

@ExtendWith(MockitoExtension.class)
class ImageAuthorizationTest {

    @Mock
    private ImageRepository imageRepository;

    @Mock
    private ObservationCritereRepository observationCritereRepository;

    @Mock
    private CritereRepository critereRepository;

    @Mock
    private ImageStorageService imageStorageService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ImageService imageService;

    private static final String EMAIL =
        "utilisateur@example.com";

    private static final int IMAGE_ID = 1;

    private static final String FILENAME =
        "image.jpeg";

    private Authentication authentication(String role) {

        return UsernamePasswordAuthenticationToken.authenticated(
            EMAIL,
            null,
            List.of(
                new SimpleGrantedAuthority("ROLE_USER"),
                new SimpleGrantedAuthority("ROLE_" + role)
            )
        );
    }
    
    private Image createImage(
        boolean botanique,
        boolean proprietaire
    ) {

        Users uploader = mock(Users.class);

        lenient().when(uploader.getEmail())
            .thenReturn(
                proprietaire
                    ? EMAIL
                    : "autre@example.com"
            );

        Image image = new Image();

        image.setChemin(FILENAME);
        image.setUploadedBy(uploader);

        if (botanique) {

            image.setCritere(
                mock(Critere.class)
            );

        } else {

            image.setObservationCritere(
                mock(ObservationCritere.class)
            );
        }

        return image;
    }

    @ParameterizedTest
    @CsvSource({
        "USER,        true,  true,  true",
        "USER,        false, true,  true",
        "ADMIN,       false, true,  true",
        "SUPER_ADMIN, false, true,  true",
        "USER,        true,  false, true",
        "USER,        false, false, false",
        "ADMIN,       true,  false, true",
        "ADMIN,       false, false, false",
        "SUPER_ADMIN, false, false, true"
    })
    void verifierAutorisationConsultation(
        String role,
        boolean proprietaire,
        boolean botanique,
        boolean autorise
    ) {

        Image image = createImage(
            botanique,
            proprietaire
        );

        when(imageRepository.findById(IMAGE_ID))
            .thenReturn(Optional.of(image));

        Authentication auth = authentication(role);

        if (autorise) {

            Path path = Path.of(FILENAME);

            when(imageStorageService.load(FILENAME))
                .thenReturn(path);

            assertEquals(
                path,
                imageService.loadAuthorizedImage(
                    IMAGE_ID,
                    auth
                )
            );

            verify(imageStorageService).load(FILENAME);

        } else {

            ResponseStatusException exception =
                assertThrows(
                    ResponseStatusException.class,
                    () -> imageService.loadAuthorizedImage(
                        IMAGE_ID,
                        auth
                    )
                );

            assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
            );

            verifyNoInteractions(imageStorageService);
        }
    }

    @ParameterizedTest
    @CsvSource({
        "USER,  true,  true",
        "USER,  false, true",
        "ADMIN, false, true",
        "USER,  false, false",
        "ADMIN, false, false"
    })
    void verifierSuppressionInterdite(
        String role,
        boolean proprietaire,
        boolean botanique
    ) {

        Image image = createImage(
            botanique,
            proprietaire
        );

        when(imageRepository.findById(IMAGE_ID))
            .thenReturn(Optional.of(image));

        Authentication auth = authentication(role);

        if (botanique) {

            assertThrows(
                AccessDeniedException.class,
                () -> imageService.delete(
                    IMAGE_ID,
                    auth
                )
            );

        } else {

            ResponseStatusException exception =
                assertThrows(
                    ResponseStatusException.class,
                    () -> imageService.delete(
                        IMAGE_ID,
                        auth
                    )
                );

            assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
            );
        }

        verify(imageRepository, never())
            .delete(any(Image.class));

        verifyNoInteractions(imageStorageService);
    }

    @ParameterizedTest
    @CsvSource({
        "ADMIN,       true,  true",
        "SUPER_ADMIN, false, true",
        "USER,        true,  false",
        "ADMIN,       true,  false",
        "SUPER_ADMIN, false, false"
    })
    void verifierSuppressionAutorisee(
        String role,
        boolean proprietaire,
        boolean botanique
    ) throws IOException {

        Image image = createImage(
            botanique,
            proprietaire
        );

        when(imageRepository.findById(IMAGE_ID))
            .thenReturn(Optional.of(image));

        TransactionSynchronizationManager
            .initSynchronization();

        try {

            assertDoesNotThrow(() ->
                imageService.delete(
                    IMAGE_ID,
                    authentication(role)
                )
            );

            verify(imageRepository).delete(image);

            verify(imageStorageService)
                .resolveFilename(FILENAME);

            // Le fichier ne doit pas être supprimé
            // avant validation de la transaction
            verify(imageStorageService, never())
                .delete(FILENAME);

            // Simulation de la validation
            TransactionSynchronizationManager
                .getSynchronizations()
                .forEach(
                    TransactionSynchronization::afterCommit
                );

            verify(imageStorageService)
                .delete(FILENAME);

        } finally {

            TransactionSynchronizationManager
                .clearSynchronization();
        }
    }

    @Test
    void consultationImagesCritereInexistantDoitRetourner404() {

        when(critereRepository.existsById(1))
            .thenReturn(false);

        ResponseStatusException exception =
            assertThrows(
                ResponseStatusException.class,
                () -> imageService.getImagesPourCritere(1)
            );

        assertEquals(
            HttpStatus.NOT_FOUND,
            exception.getStatusCode()
        );

        verifyNoInteractions(imageRepository);
        verifyNoInteractions(imageStorageService);
    }
}
