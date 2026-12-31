package com.java.planta_criteria.observation;

import com.java.planta_criteria.critere.Critere;
import com.java.planta_criteria.critere.CritereRepository;
import com.java.planta_criteria.observation.dto.ObservationDto;
import com.java.planta_criteria.observation_critere.ObservationCritere;
import com.java.planta_criteria.observation_critere.ObservationCritereRepository;
import com.java.planta_criteria.taxref.Taxref;
import com.java.planta_criteria.taxref.TaxrefRepository;
import com.java.planta_criteria.utils.DatabaseConstraintUtils;

import jakarta.persistence.EntityNotFoundException;

import com.java.planta_criteria.taxref.TaxrefNotFoundException;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.java.planta_criteria.serie.Serie;
import com.java.planta_criteria.serie.SerieRepository;
import com.java.planta_criteria.statut.Statut;
import com.java.planta_criteria.statut.StatutRepository;
import com.java.planta_criteria.serie.SerieNotFoundException;

import java.util.List;
import java.util.Objects;

@Service
public class ObservationService {

    private final ObservationRepository observationRepository;
    private final ObservationMapper observationMapper;
    private final TaxrefRepository taxrefRepository;
    private final SerieRepository serieRepository;
    private final CritereRepository critereRepository;
    private final ObservationCritereRepository observationCritereRepository;
    private final StatutRepository statutRepository;

    public ObservationService(
        ObservationRepository observationRepository,
        CritereRepository critereRepository,
        ObservationCritereRepository observationCritereRepository,
        ObservationMapper observationMapper,
        SerieRepository serieRepository,
        TaxrefRepository taxrefRepository,
        StatutRepository statutRepository
        
    ) {
        this.observationRepository = observationRepository;
        this.critereRepository = critereRepository;
        this.observationCritereRepository = observationCritereRepository;
        this.observationMapper = observationMapper;
        this.serieRepository = serieRepository;
        this.taxrefRepository = taxrefRepository;
        this.statutRepository = statutRepository;
       
    }

    @Transactional
    public ObservationDto createWithCriteresSerie(
        Integer serieId,
        Integer planteId,
        String email
    ) {

        Serie serie = serieRepository.findByIdAndUserEmail(
            Objects.requireNonNull(serieId),
            Objects.requireNonNull(email)
        ).orElseThrow(() ->
            new SerieNotFoundException(serieId)
        );

        Taxref plante = taxrefRepository.findById(
            Objects.requireNonNull(planteId)
        ).orElseThrow(() ->
            new TaxrefNotFoundException(planteId)
        );

        // Création de l'observation
        Observation observation = new Observation();

        observation.setPlante(plante);
        observation.setSerie(serie);

        Observation savedObservation =
            saveObservation(observation);

        // Récupération des critères de la plante
        List<Critere> criteres =
            critereRepository.findByPlante(plante);

        // Récupération du statut initial (une seule fois)
        Statut statutInitial = statutRepository.findByLibelle("Non vérifié")
            .orElseThrow(() ->
                new EntityNotFoundException("Statut initial introuvable")
            );

        // Création des observations de critères
        List<ObservationCritere> observationsCriteres =
            criteres.stream().map(critere -> {

                ObservationCritere oc = new ObservationCritere();

                oc.setObservation(savedObservation);
                oc.setCritere(critere);
                oc.setStatut(statutInitial);

                return oc;

            }).toList();

        observationCritereRepository.saveAll(Objects.requireNonNull(observationsCriteres));

        return observationMapper.toSearchDto(savedObservation);
    }

    private Observation saveObservation(
        Observation observation
    ) {

        try {

            return observationRepository
                .saveAndFlush(observation);

        } catch (DataIntegrityViolationException exception) {

            if (DatabaseConstraintUtils.matches(
                exception,
                "uq_observation_serie_plante"
            )) {

                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cette plante est déjà présente dans cette collection."
                );
            }

            throw exception;
        }
    }
}