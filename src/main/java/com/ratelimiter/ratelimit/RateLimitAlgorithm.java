package com.ratelimiter.ratelimit;

public interface RateLimitAlgorithm {
    RateLimitResult consume(String key, long limit, long windowSeconds);
}
