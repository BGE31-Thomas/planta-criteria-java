package com.java.planta_criteria.user;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class UserNotFoundException
        extends RuntimeException {

    public UserNotFoundException(String email) {
        super("Utilisateur introuvable : " + email);
    }
}
