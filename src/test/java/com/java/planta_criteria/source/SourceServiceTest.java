package com.java.planta_criteria.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.java.planta_criteria.source.dto.SourceDto;
import com.java.planta_criteria.utils.SlugUtils;

@ExtendWith(MockitoExtension.class)
class SourceServiceTest {

    @Mock
    private SourceRepository sourceRepository;

    @Mock
    private SourceMapper sourceMapper;

    @InjectMocks
    private SourceService sourceService;

    @Test
    void modificationSourceDoitMettreAJourAnnee() {

        Source source = new Source();

        source.setTitre("Flore botanique");
        source.setAuteur("Auteur");
        source.setAnnee(2014);

        when(sourceRepository.findById(1))
            .thenReturn(Optional.of(source));

        when(sourceRepository.saveAndFlush(source))
            .thenReturn(source);

        SourceDto dto = new SourceDto(
            1,
            "Nouvelle flore botanique",
            "Nouvel auteur",
            2025
        );

        String slug = SlugUtils.toSlug(
            source.getTitre()
        );

        sourceService.update(1, dto, slug);

        assertEquals(2025, source.getAnnee());

        assertEquals(
            "Nouvelle flore botanique",
            source.getTitre()
        );

        assertEquals(
            "Nouvel auteur",
            source.getAuteur()
        );

        verify(sourceRepository).saveAndFlush(source);
    }

    @Test
    void creationSourceIdentiqueDoitEtreRefusee() {

        SourceDto dto = new SourceDto(
            null,
            "Flora Gallica",
            "Tison",
            2014
        );

        when(
            sourceRepository.countDuplicates(
                "Flora Gallica",
                "Tison",
                2014
            )
        ).thenReturn(1L);

        ResponseStatusException exception =
            assertThrows(
                ResponseStatusException.class,
                () -> sourceService.create(dto)
            );

        assertEquals(
            HttpStatus.CONFLICT,
            exception.getStatusCode()
        );

        verify(sourceRepository, never())
            .saveAndFlush(any(Source.class));

        verifyNoInteractions(sourceMapper);
    }

    @Test
    void modificationVersSourceIdentiqueDoitEtreRefusee() {

        Source source = new Source();

        source.setTitre("Ancien titre");
        source.setAuteur("Ancien auteur");
        source.setAnnee(2000);

        when(sourceRepository.findById(1))
            .thenReturn(Optional.of(source));

        SourceDto dto = new SourceDto(
            1,
            "Flora Gallica",
            "Tison",
            2014
        );

        when(
            sourceRepository.countDuplicatesExcludingId(
                "Flora Gallica",
                "Tison",
                2014,
                1
            )
        ).thenReturn(1L);

        ResponseStatusException exception =
            assertThrows(
                ResponseStatusException.class,
                () -> sourceService.update(
                    1,
                    dto,
                    SlugUtils.toSlug("Ancien titre")
                )
            );

        assertEquals(
            HttpStatus.CONFLICT,
            exception.getStatusCode()
        );

        verify(sourceRepository, never())
            .saveAndFlush(any(Source.class));

        assertEquals("Ancien titre", source.getTitre());
        assertEquals(2000, source.getAnnee());
    }

    @Test
    void violationIndexUniqueDoitRetourner409() {

        SourceDto dto = new SourceDto(
            null,
            "Flora Gallica",
            "Tison",
            2014
        );

        // Aucun doublon détecté initialement
        when(
            sourceRepository.countDuplicates(
                "Flora Gallica",
                "Tison",
                2014
            )
        ).thenReturn(0L);

        // Simulation de la violation de l'index unique
        ConstraintViolationException violation =
            mock(ConstraintViolationException.class);

        when(violation.getConstraintName())
            .thenReturn("uq_source_titre_auteur_annee");

        when(sourceRepository.saveAndFlush(any(Source.class)))
            .thenThrow(
                new DataIntegrityViolationException(
                    "Violation de l'index unique",
                    violation
                )
            );

        ResponseStatusException exception =
            assertThrows(
                ResponseStatusException.class,
                () -> sourceService.create(dto)
            );

        assertEquals(
            HttpStatus.CONFLICT,
            exception.getStatusCode()
        );

        assertEquals(
            "Cette source bibliographique existe déjà.",
            exception.getReason()
        );

        verifyNoInteractions(sourceMapper);
    }

    @Test
    void slugDeSourceIncorrectDoitRetourner400() {

        Source source = new Source();

        source.setTitre("Flore botanique");

        when(sourceRepository.findById(1))
            .thenReturn(Optional.of(source));

        ResponseStatusException exception =
            assertThrows(
                ResponseStatusException.class,
                () -> sourceService.findById(
                    1,
                    "slug-incorrect"
                )
            );

        assertEquals(
            HttpStatus.BAD_REQUEST,
            exception.getStatusCode()
        );

        assertEquals(
            "Le slug fourni ne correspond pas au titre de la source.",
            exception.getReason()
        );

        verifyNoInteractions(sourceMapper);
    }
}
