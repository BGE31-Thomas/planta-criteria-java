package com.java.planta_criteria.security.ratelimit;

public class RateLimitExceededException
        extends RuntimeException {

    private final long retryAfter;

    public RateLimitExceededException(long retryAfter) {

        super("Trop de requêtes.");

        this.retryAfter = retryAfter;
    }

    public long getRetryAfter() {
        return retryAfter;
    }
}
