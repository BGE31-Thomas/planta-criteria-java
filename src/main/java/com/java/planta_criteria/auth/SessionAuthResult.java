package com.java.planta_criteria.auth;

import com.java.planta_criteria.auth.dto.AuthResponse;
import com.java.planta_criteria.security.session.SessionGrant;

public record SessionAuthResult(

    AuthResponse response,

    SessionGrant session

) {}