package com.java.planta_criteria.critere;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class CritereNotFoundException extends RuntimeException {

    public CritereNotFoundException(Integer id) {
        super("Critère introuvable : " + id);
    }
}
