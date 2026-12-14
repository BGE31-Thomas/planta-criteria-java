package com.java.planta_criteria.taxref;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class TaxrefNotFoundException extends RuntimeException {

    public TaxrefNotFoundException(Integer id) {
        super("Taxon introuvable : " + id);
    }
}
