package com.java.planta_criteria.observation;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.java.planta_criteria.critere.CritereRepository;
import com.java.planta_criteria.observation_critere.ObservationCritereRepository;
import com.java.planta_criteria.serie.SerieNotFoundException;
import com.java.planta_criteria.serie.SerieRepository;
import com.java.planta_criteria.statut.StatutRepository;
import com.java.planta_criteria.taxref.TaxrefRepository;

@ExtendWith(MockitoExtension.class)
class ObservationServiceTest {

    @Mock
    private SerieRepository serieRepository;

    @InjectMocks
    private ObservationService observationService;

    @Mock
    private TaxrefRepository taxrefRepository;

    @Mock 
    private ObservationRepository observationRepository;

    @Mock
    private CritereRepository critereRepository;

    @Mock
    private ObservationCritereRepository observationCritereRepository;

    @Mock
    private StatutRepository statutRepository;

    @Test
    void utilisateurNePeutPasAjouterObservationDansSerieEtrangere() {

        Integer serieId = 1;
        Integer planteId = 88560;

        String email = "autre-utilisateur@example.com";

        when(
            serieRepository.findByIdAndUserEmail(
                serieId,
                email
            )
        ).thenReturn(Optional.empty());

        assertThrows(
            SerieNotFoundException.class,
            () -> observationService.createWithCriteresSerie(
                serieId,
                planteId,
                email
            )
        );

        verify(serieRepository).findByIdAndUserEmail(
            serieId,
            email
        );

        verifyNoInteractions(
            taxrefRepository,
            observationRepository,
            critereRepository,
            observationCritereRepository,
            statutRepository
        );
    }

    
}
