package com.java.planta_criteria.observation;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ObservationRepository extends JpaRepository<Observation, Integer> {
    boolean existsBySerieIdAndPlanteCdNom(
        Integer serieId,
        Integer planteId
    );

     Optional<Observation>
                findByIdAndSerieUserEmail(
                        Integer id,
                        String userEmail
    );

}
