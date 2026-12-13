
package com.resilience.core;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import com.resilience.api.AsyncService;
import com.resilience.api.RetryCondition;
import com.resilience.policy.RetryPolicy;

public class RetryTask<T, R> {

    private final AsyncService<T, R> service;
    private final String idempotencyKey;
    private final T request;
    private final RetryPolicy retryPolicy;
    private final RetryCondition retryCondition;
    private final ScheduledExecutorService scheduler;

    private final CompletableFuture<R> result = new CompletableFuture<>();

    private int attempt = 0;
    private boolean inProgress = false;
    private boolean isStarted = false;
    private boolean isRetryScheduled = false;

    RetryTask(
            AsyncService<T, R> service,
            String idempotencyKey,
            T request,
            RetryPolicy retryPolicy,
            RetryCondition retryCondition,
            ScheduledExecutorService scheduler) {
        this.service = service;
        this.idempotencyKey = idempotencyKey;
        this.request = request;
        this.retryPolicy = retryPolicy;
        this.retryCondition = retryCondition;
        this.scheduler = scheduler;
    }

    CompletableFuture<R> start() {
        synchronized (this) {
            if (isStarted) {
                return result;
            }
            isStarted = true;
        }

        executeAttempt();
        return result;
    }

    private void executeAttempt() {
        final int currentAttempt;

        synchronized (this) {
            if (result.isDone() || inProgress || isRetryScheduled) {
                return;
            }

            inProgress = true;
            currentAttempt = ++attempt;
        }

        try {
            CompletableFuture<R> future =
                    service.execute(idempotencyKey, request);

            if (future == null) {
                handleFailure(
                        new IllegalStateException("Service returned null future"),
                        currentAttempt
                );
                return;
            }

            future.whenComplete((response, error) -> {
                if (error != null) {
                    handleFailure(error, currentAttempt);
                } else {
                    handleSuccess(response, currentAttempt);
                }
            });

        } catch (Exception e) {
            handleFailure(e, currentAttempt);
        }
    }

    private void handleSuccess(R response, int currentAttempt) {
        synchronized (this) {
            if (result.isDone() || !inProgress || currentAttempt != attempt) {
                return;
            }
            inProgress = false;
        }

        result.complete(response);
    }

    private void handleFailure(Throwable error, int currentAttempt) {
        final long delay;

        synchronized (this) {
            if (result.isDone()
                    || !inProgress
                    || isRetryScheduled
                    || currentAttempt != attempt) {
                return;
            }

            inProgress = false;

            int usedAttempt = currentAttempt - 1;

            if (!retryCondition.shouldRetry(error)
                    || retryPolicy.getMaxRetries() <= usedAttempt) {
                result.completeExceptionally(error);
                return;
            }

            isRetryScheduled = true;
            delay = retryPolicy.getRetryDelay(usedAttempt + 1).toMillis();
        }

        try {
            scheduler.schedule(() -> {
                synchronized (this) {
                    if (result.isDone() || !isRetryScheduled) {
                        return;
                    }
                    isRetryScheduled = false;
                }

                executeAttempt();
            }, delay, TimeUnit.MILLISECONDS);

        } catch (Exception e) {
            synchronized (this) {
                isRetryScheduled = false;
            }
            result.completeExceptionally(e);
        }
    }
}
