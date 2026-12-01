package com.java.planta_criteria.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import jakarta.validation.constraints.Size;

public class RegisterDto {
    
    @NotBlank
    @Email
    private String email;

    @NotBlank
    @Size(min = 3)
    private String username;

    @NotBlank
    @Size(min = 13)
    @Pattern(
        regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^a-zA-Z0-9]).+$",
        message = "Le mot de passe doit contenir une minuscule, une majuscule, un chiffre et un caractère spécial."
    )
    private String password;

    public RegisterDto() {
    }

    public RegisterDto(String email, String username, String password) {
        this.email = email;
        this.username = username;
        this.password = password;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
