package com.java.planta_criteria.security.audit;

import java.util.Set;

public record AdminRoleChangedEvent(

    Integer actorId,
    Integer targetId,
    Set<String> previousRoles,
    Set<String> newRoles

) {

    public AdminRoleChangedEvent {
        previousRoles = Set.copyOf(previousRoles);
        newRoles = Set.copyOf(newRoles);
    }
}
