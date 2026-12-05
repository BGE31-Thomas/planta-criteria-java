package com.java.planta_criteria.user.dto;

public record UserAdminDto(
    Integer id,
    String username,
    String email,
    boolean admin,
    boolean superAdmin,
    String nom
) {}
