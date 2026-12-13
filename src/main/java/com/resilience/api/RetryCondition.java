package com.resilience.api;

public interface RetryCondition {

    boolean shouldRetry(Throwable Error);
}