package com.java.planta_criteria.auth;

import java.util.Map;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.java.planta_criteria.security.ratelimit.RateLimitExceededException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(EmailAlreadyUsedException.class)
    public ResponseEntity<Map<String, String>> handleEmailExists(
        EmailAlreadyUsedException ex
    ) {
        return ResponseEntity
            .status(HttpStatus.CONFLICT)
            .body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(UsernameAlreadyUsedException.class)
    public ResponseEntity<Map<String, String>> handleUsernameExists(
        UsernameAlreadyUsedException ex
    ) {
        return ResponseEntity
            .status(HttpStatus.CONFLICT)
            .body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<Map<String, Object>>
            handleRateLimitExceeded(
                RateLimitExceededException exception
            ) {

        return ResponseEntity
            .status(HttpStatus.TOO_MANY_REQUESTS)

            .header(
                HttpHeaders.RETRY_AFTER,
                Long.toString(
                    exception.getRetryAfter()
                )
            )

            .cacheControl(CacheControl.noStore())

            .body(Map.of(
                "status", 429,
                "message",
                "Trop de requêtes. Veuillez réessayer ultérieurement."
            ));
    }
}
