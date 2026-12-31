package com.java.planta_criteria.source;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SourceRepository
    extends JpaRepository<Source, Integer> {

    @Query("""
        SELECT COUNT(s)
        FROM Source s
        WHERE LOWER(TRIM(s.titre)) = LOWER(TRIM(:titre))
          AND LOWER(TRIM(s.auteur)) = LOWER(TRIM(:auteur))
          AND s.annee = :annee
        """)
    long countDuplicates(
        @Param("titre") String titre,
        @Param("auteur") String auteur,
        @Param("annee") Integer annee
    );

    @Query("""
        SELECT COUNT(s)
        FROM Source s
        WHERE LOWER(TRIM(s.titre)) = LOWER(TRIM(:titre))
          AND LOWER(TRIM(s.auteur)) = LOWER(TRIM(:auteur))
          AND s.annee = :annee
          AND s.id <> :id
        """)
    long countDuplicatesExcludingId(
        @Param("titre") String titre,
        @Param("auteur") String auteur,
        @Param("annee") Integer annee,
        @Param("id") Integer id
    );
}
