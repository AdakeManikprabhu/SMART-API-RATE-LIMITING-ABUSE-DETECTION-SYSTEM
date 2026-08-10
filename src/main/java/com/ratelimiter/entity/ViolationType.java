package com.ratelimiter.entity;

public enum ViolationType {
    RATE_LIMIT_EXCEEDED,
    EXCESSIVE_BURST,
    FAILED_AUTHENTICATION,
    ENDPOINT_SCANNING,
    HIGH_ERROR_RATE,
    SUSPICIOUS_IP_ACTIVITY
}
