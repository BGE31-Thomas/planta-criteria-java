package com.java.planta_criteria.auth;

public class EmailAlreadyUsedException
    extends RuntimeException {

    public EmailAlreadyUsedException() {

        super("Cette adresse email est déjà utilisée.");
    }
}
