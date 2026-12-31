package com.securefindings.security;

interface RateLimitMetrics {

    RateLimitMetrics NOOP = new RateLimitMetrics() {
    };

    default void recordAllowed() {
    }

    default void recordAllowed(String quota) {
        recordAllowed();
    }

    default void recordRateLimited() {
    }

    default void recordRateLimited(String quota) {
        recordRateLimited();
    }

    default void recordUnavailable() {
    }

    default void recordUnavailable(String quota) {
        recordUnavailable();
    }
}
