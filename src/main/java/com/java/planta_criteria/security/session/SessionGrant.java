package com.java.planta_criteria.security.session;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.time.OffsetDateTime;
import java.util.UUID;

public record SessionGrant(

    UUID sessionId,

    long userId,

    OffsetDateTime expiresAt,

    @JsonIgnore
    String refreshToken

) {

    @Override
    public String toString() {
        return "SessionGrant[redacted]";
    }
}
