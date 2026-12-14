package com.java.planta_criteria.serie;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class SerieNotFoundException extends RuntimeException {

    public SerieNotFoundException(Integer id) {
        super("Taxon introuvable : " + id);
    }
}
