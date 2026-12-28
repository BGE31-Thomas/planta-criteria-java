package com.java.planta_criteria.observation_critere;

import com.java.planta_criteria.observation_critere.dto.ObservationCritereCreateDto;
import com.java.planta_criteria.observation_critere.dto.ObservationCritereDto;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/observationsCritere/")
@PreAuthorize("hasRole('USER')")
public class ObservationCritereController {

    private final ObservationCritereService observationCritereService;

    public ObservationCritereController(
        ObservationCritereService observationCritereService
    ) {
        this.observationCritereService = observationCritereService;
    }

    @PostMapping
    public ObservationCritereDto create(
        @Valid @RequestBody ObservationCritereCreateDto dto,
        Authentication authentication
    ) {
        return observationCritereService.create(
            dto,
            authentication.getName()
        );
    }

    @PutMapping("/statut")
    public ObservationCritereDto update(
        @Valid @RequestBody ObservationCritereCreateDto dto,
        Authentication authentication
    ) {
        return observationCritereService.update(
            dto,
            authentication.getName()
        );
    }
}
