
package com.resilience.core;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledExecutorService;

import com.resilience.api.AsyncService;
import com.resilience.api.RetryCondition;
import com.resilience.policy.RetryPolicy;

public class RetryExecutor<T, R> implements AsyncService<T, R>  {

    private final ScheduledExecutorService scheduler;
    private final AsyncService<T, R> service;
    private final RetryPolicy retryPolicy;
    private final RetryCondition retryCondition;

    public RetryExecutor(ScheduledExecutorService scheduler,
        AsyncService<T, R> service,
        RetryPolicy retryPolicy,
        RetryCondition retryCondition
    ) {
        this.scheduler = Objects.requireNonNull(scheduler);
        this.service = Objects.requireNonNull(service, "service must not be null");
        this.retryPolicy = Objects.requireNonNull(retryPolicy, "retryPolicy must not be null");
        this.retryCondition =  Objects.requireNonNull(retryCondition, "retryCondition must not be null");

    }

    public CompletableFuture<R> execute(
            String idempotencyKey,
            T request
            ) {

        Objects.requireNonNull(idempotencyKey, "idempotencyKey must not be null");
        RetryTask<T, R> retryTask = new RetryTask<>(
                service,
                idempotencyKey,
                request,
                retryPolicy,
                retryCondition,
                scheduler
        );

        return retryTask.start();
    }
}
