package com.niteshmishra.payflow.config;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
public class RateLimiterService {

    private final ConcurrentMap<Long, Bucket> merchantBuckets = new ConcurrentHashMap<>();

    public boolean tryConsume(Long merchantId) {
        Bucket bucket = merchantBuckets.computeIfAbsent(merchantId, this::createNewBucket);
        return bucket.tryConsume(1);
    }

    private Bucket createNewBucket(Long merchantId) {
        Bandwidth limit = Bandwidth.classic(10, Refill.greedy(10, Duration.ofMinutes(1)));
        return Bucket.builder().addLimit(limit).build();
    }
}