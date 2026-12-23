package com.java.planta_criteria.serie;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.java.planta_criteria.serie.dto.SerieDto;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SerieOwnershipTest {

    private static final Integer SERIE_ID = 42;

    private static final String OWNER =
        "proprietaire@example.com";

    private static final String OTHER_USER =
        "autre@example.com";

    @Mock
    private SerieRepository serieRepository;

    @Mock
    private SerieMapper serieMapper;

    @InjectMocks
    private SerieService serieService;

    @Test
    void proprietairePeutConsulterSaCollection() {

        Serie serie = new Serie();

        serie.setIntitule("Collection test");

        SerieDto expected = mock(SerieDto.class);

        when(
            serieRepository.findByIdAndUserEmail(
                SERIE_ID,
                OWNER
            )
        ).thenReturn(Optional.of(serie));

        when(serieMapper.toDto(serie))
            .thenReturn(expected);

        SerieDto result = serieService.findById(
            SERIE_ID,
            "collection-test",
            OWNER
        );

        assertSame(expected, result);
    }

    @Test
    void utilisateurNePeutPasConsulterCollectionAutrui() {

        when(
            serieRepository.findByIdAndUserEmail(
                SERIE_ID,
                OTHER_USER
            )
        ).thenReturn(Optional.empty());

        assertThrows(
            SerieNotFoundException.class,
            () -> serieService.findById(
                SERIE_ID,
                "collection-test",
                OTHER_USER
            )
        );

        verifyNoInteractions(serieMapper);
    }

    
}
