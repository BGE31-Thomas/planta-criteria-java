package com.java.planta_criteria.security.ratelimit;

public class RateLimitExceededException
        extends RuntimeException {

    private final long retryAfter;
    private final RateLimitService.Rule rule;

    public RateLimitExceededException(
        long retryAfter,
        RateLimitService.Rule rule
    ) {

        super("Trop de requêtes.");

        this.retryAfter = retryAfter;
        this.rule = rule;
    }

    public long getRetryAfter() {
        return retryAfter;
    }

    public RateLimitService.Rule getRule() {
        return rule;
    }
}