package com.java.planta_criteria.auth.dto;

import java.util.Set;

public record AuthResponse(
        String token,
        Integer id,
        String email,
        String username,
        Set<String> roles
) {
}