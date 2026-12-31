package com.java.planta_criteria.critere;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.java.planta_criteria.critere.dto.CritereUpdateDto;
import com.java.planta_criteria.source.SourceRepository;
import com.java.planta_criteria.taxref.Taxref;
import com.java.planta_criteria.taxref.TaxrefRepository;
import com.java.planta_criteria.user.UserRepository;
import com.java.planta_criteria.utils.SlugUtils;


@ExtendWith(MockitoExtension.class)
class CritereServiceTest {

    @Mock
    private CritereRepository critereRepository;

    @Mock
    private TaxrefRepository taxrefRepository;

    @Mock
    private CritereMapper critereMapper;

    @Mock
    private SourceRepository sourceRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CritereService critereService;
    
    @Test
    void changementDePlanteDoitEtreInterdit() {

        Taxref plante = mock(Taxref.class);

        when(plante.getCdNom()).thenReturn(100);

        Critere critere = new Critere();

        critere.setPlante(plante);
        critere.setDescription("Description initiale");

        when(critereRepository.findById(1))
            .thenReturn(Optional.of(critere));

        CritereUpdateDto dto = new CritereUpdateDto(
            1,
            "Feuille",
            "Nouvelle description",
            1,
            200
        );

        String slug = SlugUtils.toSlug(
            critere.getDescription()
        );

        ResponseStatusException exception =
            assertThrows(
                ResponseStatusException.class,
                () -> critereService.update(
                    1,
                    dto,
                    slug
                )
            );

        assertEquals(
            HttpStatus.BAD_REQUEST,
            exception.getStatusCode()
        );

        verify(critereRepository, never())
            .save(any(Critere.class));

        verifyNoInteractions(sourceRepository);

        assertEquals(
            100,
            critere.getPlante().getCdNom()
        );
    }

    @Test
    void slugIncorrectDoitEmpecherConsultationDesCriteres() {

        Taxref plante = mock(Taxref.class);

        when(plante.getNomCompletHtml())
            .thenReturn("Plantago major L.");

        when(taxrefRepository.findById(1))
            .thenReturn(Optional.of(plante));

        ResponseStatusException exception =
            assertThrows(
                ResponseStatusException.class,
                () -> critereService.findByPlante(
                    1,
                    "slug-incorrect"
                )
            );

        assertEquals(
            HttpStatus.BAD_REQUEST,
            exception.getStatusCode()
        );

        assertEquals(
            "Le slug fourni est incorrect.",
            exception.getReason()
        );

        verifyNoInteractions(critereRepository);
        verifyNoInteractions(critereMapper);
    }
}
