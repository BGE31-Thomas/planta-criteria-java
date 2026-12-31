package com.java.planta_criteria.user.dto;

import jakarta.validation.constraints.NotNull;

public record UserRoleUpdateDto(
  
    @NotNull
    Boolean admin

) {}
