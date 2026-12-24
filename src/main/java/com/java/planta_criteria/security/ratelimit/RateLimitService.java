package com.java.planta_criteria.security.ratelimit;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;

import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class RateLimitService {

    public enum Rule {

        LOGIN_IP(5, Duration.ofMinutes(1)),
        LOGIN_ACCOUNT(10, Duration.ofMinutes(15)),

        REGISTER_IP(5, Duration.ofHours(1)),

        FORGOT_IP(5, Duration.ofHours(1)),
        FORGOT_ACCOUNT(3, Duration.ofHours(1)),

        REFRESH_IP(20, Duration.ofMinutes(1)),
        LOGOUT_IP(20, Duration.ofMinutes(1)),

        RESET_IP(5, Duration.ofMinutes(1)),
        VERIFY_IP(10, Duration.ofMinutes(1)),

        SEARCH_USER(60, Duration.ofMinutes(1)),
        UPLOAD_USER(10, Duration.ofMinutes(1)),

        API_USER(120, Duration.ofMinutes(1)),
        API_IP(240, Duration.ofMinutes(1));

        private final long capacity;
        private final Duration period;

        Rule(long capacity, Duration period) {
            this.capacity = capacity;
            this.period = period;
           
        }

        
    }

    private record BucketKey(
        Rule rule,
        String identity
    ) {}

    private final Cache<BucketKey, Bucket> buckets =
        Caffeine.newBuilder()
            .maximumSize(50000)
            .expireAfterAccess(Duration.ofHours(2))
            .build();

    private Bucket createBucket(Rule rule) {

        return Bucket.builder()
            .addLimit(limit -> limit
                .capacity(rule.capacity)
                .refillGreedy(
                    rule.capacity,
                    rule.period
                )
            )
            .build();
    }

    public long consume(
        Rule rule,
        String identity
    ) {

        BucketKey key = new BucketKey(
            rule,
            identity
        );

        Bucket bucket = buckets.get(
            key,
            k -> createBucket(k.rule())
        );

        ConsumptionProbe probe =
            bucket.tryConsumeAndReturnRemaining(1);

        if (probe.isConsumed()) {
            return 0;
        }

        return Math.max(
            1L,
            (long) Math.ceil(
                probe.getNanosToWaitForRefill()
                    / 1_000_000_000.0
            )
        );
    }

   public void require(
        Rule rule,
        String identity
    ) {

        long retryAfter = consume(rule, identity);

        if (retryAfter > 0) {

            throw new RateLimitExceededException(
                retryAfter,
                rule
            );
        }
    }
}
