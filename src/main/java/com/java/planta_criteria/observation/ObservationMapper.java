package com.java.planta_criteria.observation;

import org.springframework.stereotype.Component;

import com.java.planta_criteria.observation.dto.ObservationDto;
import com.java.planta_criteria.observation_critere.ObservationCritereMapper;
import com.java.planta_criteria.serie.SerieMapper;
import com.java.planta_criteria.taxref.TaxrefMapper;


@Component
public class ObservationMapper {

    private final ObservationCritereMapper observationCritereMapper;
    private final TaxrefMapper taxrefMapper;

    public ObservationMapper(
        ObservationCritereMapper observationCritereMapper,
        TaxrefMapper taxrefMapper
    ) {
        this.observationCritereMapper = observationCritereMapper;
        this.taxrefMapper = taxrefMapper;
    }

    public ObservationDto toSearchDto(Observation observation) {

        return new ObservationDto(
            observation.getId(),

            observation.getPlante() != null
                ? taxrefMapper.toSearchDto(observation.getPlante())
                : null,
            observation.getObservationsCritere()
                .stream()
                .map(observationCritereMapper::toSearchDto)
                .toList()
        );
    }
}