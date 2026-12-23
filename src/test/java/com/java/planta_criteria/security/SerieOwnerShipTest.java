package com.java.planta_criteria.security;

import com.java.planta_criteria.serie.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SerieOwnershipTest {

    @Mock
    private SerieRepository serieRepository;

    @Mock
    private SerieMapper serieMapper;

    @InjectMocks
    private SerieService serieService;

    @Test
    void utilisateurNePeutPasConsulterUneCollectionNonPossedee() {

        Integer serieId = 1;
        String email = "utilisateur@example.com";

        when(
            serieRepository.findByIdAndUserEmail(
                serieId,
                email
            )
        ).thenReturn(Optional.empty());

        assertThrows(
            SerieNotFoundException.class,
            () -> serieService.findById(
                serieId,
                "collection-test",
                email
            )
        );

        verify(serieRepository)
            .findByIdAndUserEmail(serieId, email);

        verifyNoInteractions(serieMapper);
    }
}
