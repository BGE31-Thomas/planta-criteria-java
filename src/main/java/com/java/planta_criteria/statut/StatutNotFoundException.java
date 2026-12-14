package com.java.planta_criteria.statut;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class StatutNotFoundException extends RuntimeException {

    public StatutNotFoundException(Integer id) {
        super("Statut introuvable : " + id);
    }

    public StatutNotFoundException(String libelle) {
        super("Statut introuvable : " + libelle);
    }
}
