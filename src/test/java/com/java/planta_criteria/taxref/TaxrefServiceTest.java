package com.java.planta_criteria.taxref;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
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

@ExtendWith(MockitoExtension.class)
public class TaxrefServiceTest {

    @Mock
    private TaxrefRepository taxrefRepository;
    
    @InjectMocks
    private TaxrefService taxrefService;

    @Mock
    private TaxrefMapper taxrefMapper;
    
    @Test
    void slugDePlanteIncorrectDoitRetourner400() {

        Taxref plante = mock(Taxref.class);

        when(plante.getNomCompletHtml())
            .thenReturn("Plantago major L.");

        when(taxrefRepository.findById(1))
            .thenReturn(Optional.of(plante));

        ResponseStatusException exception =
            assertThrows(
                ResponseStatusException.class,
                () -> taxrefService.findByIdOrValidTaxon(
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

        verifyNoInteractions(taxrefMapper);
    }
}
