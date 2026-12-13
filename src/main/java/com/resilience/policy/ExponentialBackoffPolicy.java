package com.resilience.policy;

import java.time.Duration;
import java.util.Objects;

public class ExponentialBackoffPolicy implements RetryPolicy {

    private final Duration timeout;
    private final int maxRetries;
    private final Duration initialDelay;
    private final double multiplier;
    private final Duration maxDelay;

    public ExponentialBackoffPolicy(Duration timeout, int maxRetries, Duration initialDelay, double multiplier, Duration maxDelay) {
        this.timeout = Objects.requireNonNull(timeout, "timeout must not be null");
        this.initialDelay = Objects.requireNonNull(initialDelay, "initialDelay must not be null");
        this.maxDelay = Objects.requireNonNull(maxDelay, "maxDelay must not be null");

        if (timeout.isNegative()) {
            throw new IllegalArgumentException("timeout must not be negative");
        }
        if (maxRetries < 0) {
            throw new IllegalArgumentException("maxRetries must not be negative");
        }
        if (initialDelay.isNegative()) {
            throw new IllegalArgumentException("initialDelay must not be negative");
        }
        if (!Double.isFinite(multiplier) || multiplier <= 0) {
            throw new IllegalArgumentException("multiplier must be finite and greater than zero");
        }
        if (maxDelay.isNegative() || maxDelay.isZero() || maxDelay.compareTo(initialDelay) < 0) {
            throw new IllegalArgumentException("maxDelay must be finite and greater than zero");
        }
        if (multiplier != Math.floor(multiplier)) {
            throw new IllegalArgumentException("multiplier must be a whole number");
        }
        this.maxRetries = maxRetries;
        this.multiplier = multiplier;
    }

    @Override
    public Duration getTimeout() {
        return timeout;
    }

    @Override
    public int getMaxRetries() {
        return maxRetries;
    }

    @Override
    public Duration getRetryDelay(int retryAttempt) {

        if (retryAttempt < 1) {
            throw new IllegalArgumentException("retryAttempt must be at least 1");
        }

        double scale = Math.pow(multiplier, retryAttempt - 1);

        if (!Double.isFinite(scale)) {
            return maxDelay;
        }

        Duration calculatedDelay = initialDelay.multipliedBy((long) scale);

        return calculatedDelay.compareTo(maxDelay) > 0
            ? maxDelay
            : calculatedDelay;
    }
}