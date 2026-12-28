package com.java.planta_criteria.observation_critere;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.java.planta_criteria.critere.CritereRepository;
import com.java.planta_criteria.observation.ObservationNotFoundException;
import com.java.planta_criteria.observation.ObservationRepository;
import com.java.planta_criteria.observation_critere.dto.ObservationCritereCreateDto;
import com.java.planta_criteria.statut.StatutRepository;

@ExtendWith(MockitoExtension.class)
class ObservationCritereServiceTest {

    @Mock
    private ObservationCritereMapper mapper;

    @Mock
    private CritereRepository critereRepository;

    @Mock
    private StatutRepository statutRepository;

    @Mock
    private ObservationRepository observationRepository;

    @Mock
    private ObservationCritereRepository observationCritereRepository;

    @InjectMocks
    private ObservationCritereService observationCritereService;

    @Test
    void utilisateurNePeutPasModifierCritereEtranger() {

        String email = "autre-utilisateur@example.com";

        ObservationCritereCreateDto dto =
            mock(ObservationCritereCreateDto.class);

        when(dto.observation_id()).thenReturn(10);

        when(
            observationCritereRepository
                .findByIdAndObservationSerieUserEmail(10, email)
        ).thenReturn(Optional.empty());

        assertThrows(
            ObservationCritereNotFoundException.class,
            () -> observationCritereService.update(dto, email)
        );

        verify(observationCritereRepository)
            .findByIdAndObservationSerieUserEmail(10, email);

        verifyNoMoreInteractions(observationCritereRepository);

        verifyNoInteractions(statutRepository, mapper);
    }

    @Test
    void utilisateurNePeutPasAjouterCritereDansObservationEtrangere() {

        String email = "autre-utilisateur@example.com";

        ObservationCritereCreateDto dto =
            mock(ObservationCritereCreateDto.class);

        when(dto.observation_id()).thenReturn(20);

        when(
            observationRepository
                .findByIdAndSerieUserEmail(20, email)
        ).thenReturn(Optional.empty());

        assertThrows(
            ObservationNotFoundException.class,
            () -> observationCritereService.create(dto, email)
        );

        verify(observationRepository)
            .findByIdAndSerieUserEmail(20, email);

        verifyNoInteractions(
            critereRepository,
            statutRepository,
            observationCritereRepository,
            mapper
        );
    }
}
