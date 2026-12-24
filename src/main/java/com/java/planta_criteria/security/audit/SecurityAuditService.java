package com.java.planta_criteria.security.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class SecurityAuditService {

    private static final Logger LOGGER =
        LoggerFactory.getLogger("SECURITY_AUDIT");

    public void authenticationRequired(String reason) {

        LOGGER.warn(
            "event=AUTHENTICATION_REQUIRED status=401 reason={}",
            reason
        );
    }

    public void accessDenied(String reason) {

        LOGGER.warn(
            "event=ACCESS_DENIED status=403 reason={}",
            reason
        );
    }

    public void invalidJwt(String reason) {

        LOGGER.warn(
            "event=JWT_INVALID reason={}",
            reason
        );
    }

    public void expiredJwt() {

        LOGGER.info(
            "event=JWT_EXPIRED"
        );
    }

    public void rateLimitExceeded(String rule) {

        LOGGER.warn(
            "event=RATE_LIMIT_EXCEEDED status=429 rule={}",
            rule
        );
    }
}