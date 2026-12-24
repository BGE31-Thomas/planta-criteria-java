package com.java.planta_criteria.security.ratelimit;

import com.java.planta_criteria.security.audit.SecurityAuditService;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RateLimitExceptionHandler {

    private final SecurityAuditService securityAuditService;

    public RateLimitExceptionHandler(
        SecurityAuditService securityAuditService
    ) {
        this.securityAuditService = securityAuditService;
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<Map<String, Object>> handleRateLimitExceeded(
        RateLimitExceededException exception,
        HttpServletRequest request
    ) {

        securityAuditService.rateLimitExceeded(
            exception.getRule().name(),
            request.getRemoteAddr()
        );

        return ResponseEntity
            .status(HttpStatus.TOO_MANY_REQUESTS)
            .contentType(MediaType.APPLICATION_JSON)
            .header(
                HttpHeaders.RETRY_AFTER,
                Long.toString(exception.getRetryAfter())
            )
            .header(
                HttpHeaders.CACHE_CONTROL,
                "no-store"
            )
            .body(Map.of(
                "status", 429,
                "message",
                "Trop de requêtes. Veuillez réessayer ultérieurement."
            ));
    }
}
