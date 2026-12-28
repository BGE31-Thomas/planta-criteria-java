package com.java.planta_criteria.observation;

import com.java.planta_criteria.observation.dto.ObservationCreateDto;
import com.java.planta_criteria.observation.dto.ObservationDto;
import com.java.planta_criteria.serie.SerieService;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/observations")
@PreAuthorize("hasRole('USER')")
public class ObservationController {

    private final SerieService serieService;

    public ObservationController(
        SerieService serieService
    ) {
        this.serieService = serieService;
    }

    @PostMapping
    public ObservationDto addObservation(
        @Valid @RequestBody ObservationCreateDto dto,
        Authentication authentication
    ) {
        return serieService.addObservation(
            dto.getSerieId(),
            dto.getPlanteId(),
            authentication.getName()
        );
    }
}