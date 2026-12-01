package com.java.planta_criteria.auth;

public class UsernameAlreadyUsedException extends RuntimeException {
    public UsernameAlreadyUsedException() {
        super("Ce nom d'utilisateur est déjà utilisé.");
    }
}
