package com.resilience.policy;

import java.time.Duration;

public interface RetryPolicy {

    Duration getTimeout();
    int getMaxRetries();
    Duration getRetryDelay(int retryAttempt);

}
