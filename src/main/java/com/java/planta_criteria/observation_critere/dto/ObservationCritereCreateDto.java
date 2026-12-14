package com.java.planta_criteria.observation_critere.dto;

public record ObservationCritereCreateDto(
    Integer observation_id,
    Integer critere_id,
    Integer statut_id,
    String slug
){

}
