package com.java.planta_criteria.observation_critere;

import com.java.planta_criteria.critere.Critere;
import com.java.planta_criteria.critere.CritereNotFoundException;
import com.java.planta_criteria.critere.CritereRepository;

import com.java.planta_criteria.observation.Observation;
import com.java.planta_criteria.observation.ObservationNotFoundException;
import com.java.planta_criteria.observation.ObservationRepository;

import com.java.planta_criteria.observation_critere.dto.ObservationCritereCreateDto;
import com.java.planta_criteria.observation_critere.dto.ObservationCritereDto;

import com.java.planta_criteria.statut.Statut;
import com.java.planta_criteria.statut.StatutNotFoundException;
import com.java.planta_criteria.statut.StatutRepository;
import com.java.planta_criteria.utils.DatabaseConstraintUtils;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Objects;

@Service
@Transactional(readOnly = true)
public class ObservationCritereService {

    private final ObservationCritereMapper mapper;
    private final CritereRepository critereRepository;
    private final StatutRepository statutRepository;
    private final ObservationRepository observationRepository;
    private final ObservationCritereRepository observationCritereRepository;

    public ObservationCritereService(
        ObservationCritereMapper mapper,
        CritereRepository critereRepository,
        StatutRepository statutRepository,
        ObservationRepository observationRepository,
        ObservationCritereRepository observationCritereRepository
    ) {
        this.mapper = mapper;
        this.critereRepository = critereRepository;
        this.statutRepository = statutRepository;
        this.observationRepository = observationRepository;
        this.observationCritereRepository = observationCritereRepository;
    }


    @Transactional
    public ObservationCritereDto create(
        ObservationCritereCreateDto dto,
        String userEmail
    ) {

        Observation observation = observationRepository
            .findByIdAndSerieUserEmail(
                dto.observation_id(),
                userEmail
            )
            .orElseThrow(() ->
                new ObservationNotFoundException(
                    dto.observation_id()
                )
            );

        Critere critere = critereRepository
            .findById(dto.critere_id())
            .orElseThrow(() ->
                new CritereNotFoundException(
                    dto.critere_id()
                )
            );

        // Vérification de la cohérence botanique
        if (!Objects.equals(
            observation.getPlante().getCdNom(),
            critere.getPlante().getCdNom()
        )) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Le critère ne correspond pas à la plante observée."
            );
        }

        if (observationCritereRepository
            .existsByObservationIdAndCritereId(
                dto.observation_id(),
                dto.critere_id()
            )) {

            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Ce critère est déjà présent dans cette observation."
            );
        }

        Statut statut = statutRepository
            .findById(dto.statut_id())
            .orElseThrow(() ->
                new StatutNotFoundException(
                    dto.statut_id()
                )
            );

        ObservationCritere observationCritere =
            new ObservationCritere();

        observationCritere.setObservation(observation);
        observationCritere.setCritere(critere);
        observationCritere.setStatut(statut);

        ObservationCritere saved =
            saveObservationCritere(observationCritere);

        return mapper.toSearchDto(saved);
    }

    private ObservationCritere saveObservationCritere(
        ObservationCritere observationCritere
    ) {

        try {

            return observationCritereRepository
                .saveAndFlush(observationCritere);

        } catch (DataIntegrityViolationException exception) {

            if (DatabaseConstraintUtils.matches(
                exception,
                "uq_observation_critere"
            )) {

                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Ce critère est déjà présent dans cette observation."
                );
            }

            throw exception;
        }
    }

    @Transactional
    public ObservationCritereDto update(ObservationCritereCreateDto dto, String userEmail) {

        ObservationCritere observationCritere =
        findOwnedObservationCritere(
            dto.observation_id(),
            userEmail
        );

        Statut statut = statutRepository
            .findById(dto.statut_id())
            .orElseThrow(() ->
                new StatutNotFoundException(dto.statut_id())
            );

        observationCritere.setStatut(statut);

        ObservationCritere saved =
            observationCritereRepository.save(
                observationCritere
            );

        return mapper.toSearchDto(saved);
    }

    private ObservationCritere findOwnedObservationCritere(
        Integer id,
        String userEmail
    ) {
        return observationCritereRepository
            .findByIdAndObservationSerieUserEmail(
                id,
                userEmail
            )
            .orElseThrow(() ->
                new ObservationCritereNotFoundException(id)
            );
    }
}
