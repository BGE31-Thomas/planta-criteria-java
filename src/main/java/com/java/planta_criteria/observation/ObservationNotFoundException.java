package com.java.planta_criteria.observation;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class ObservationNotFoundException extends RuntimeException {

    public ObservationNotFoundException(Integer id) {
        super("Observation introuvable : " + id);
    }
}
