package com.java.planta_criteria.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class PasswordResetDto {

    @NotBlank
    @Pattern(
        regexp = "^[A-Za-z0-9_-]{43}$",
        message = "Le token de réinitialisation est invalide."
    )
    private String token;
    private String password;

    public PasswordResetDto() {
    }   

    public PasswordResetDto(String token, String password) {
        this.token = token;
        this.password = password;
    }
    
    public String getToken() {
        return token;
    }
    public void setToken(String token) {
        this.token = token;
    }
    public String getPassword() {
        return password;
    }
    public void setPassword(String password) {
        this.password = password;
    }

    // getters/setters
}
