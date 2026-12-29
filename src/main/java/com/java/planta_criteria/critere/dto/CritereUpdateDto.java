package com.java.planta_criteria.critere.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CritereUpdateDto(

    @Positive
    Integer id,

    @NotBlank
    @Size(max = 255)
    String organe,

    @NotBlank
    @Size(max = 10000)
    String description,

    @NotNull
    @Positive
    Integer source_id,

    @NotNull
    @Positive
    Integer plante_id

) {}
