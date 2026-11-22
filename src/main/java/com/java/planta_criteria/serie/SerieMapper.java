package com.java.planta_criteria.serie;

import org.springframework.stereotype.Component;

import com.java.planta_criteria.serie.dto.SerieDto;
import com.java.planta_criteria.serie.dto.SerieSearchDto;
import com.java.planta_criteria.observation.ObservationMapper;



@Component
public class SerieMapper {

    private ObservationMapper observationMapper;

    public SerieMapper(ObservationMapper observationMapper) {
        this.observationMapper = observationMapper;
    }

    public SerieSearchDto toSearchDto(Serie serie) {
        return new SerieSearchDto(
            serie.getId(),
            serie.getIntitule(),
            serie.getLieu(),
            serie.getDate()
        );
    }

    public SerieDto toDto(Serie serie) {
        return new SerieDto(
            serie.getId(),
            serie.getIntitule(),
            serie.getLieu(),
            serie.getDate(),
            serie.getObservations()
                .stream()
                .map(observationMapper::toSearchDto)
                .toList()
        );
    }
}
