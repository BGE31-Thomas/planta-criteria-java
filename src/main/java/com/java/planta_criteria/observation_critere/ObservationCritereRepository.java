package com.java.planta_criteria.observation_critere;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ObservationCritereRepository extends JpaRepository<ObservationCritere, Integer> {
        Optional<ObservationCritere>
                findByIdAndObservationSerieUserEmail(
                        Integer id,
                        String userEmail
        );

        boolean existsByObservationIdAndCritereId(
                Integer observationId,
                Integer critereId
        );
}
