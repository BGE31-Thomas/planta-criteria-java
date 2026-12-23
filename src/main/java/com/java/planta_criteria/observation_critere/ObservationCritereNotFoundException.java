package com.java.planta_criteria.observation_critere;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class ObservationCritereNotFoundException
        extends RuntimeException {

    public ObservationCritereNotFoundException(Integer id) {
        super("ObservationCritere introuvable : " + id);
    }
}
