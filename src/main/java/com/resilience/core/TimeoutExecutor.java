
package com.resilience.core;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import com.resilience.api.AsyncService;

public class TimeoutExecutor<T, R> implements AsyncService<T, R> {

    private final AsyncService<T, R> service;
    private final Duration timeout;
    private final ScheduledExecutorService scheduler;
    

    public TimeoutExecutor(
            AsyncService<T, R> service,
            Duration timeout,
            ScheduledExecutorService scheduler) {

        this.service = Objects.requireNonNull(service);
        this.timeout = Objects.requireNonNull(timeout);
        this.scheduler = Objects.requireNonNull(scheduler);
        
        if (timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException(
                    "Timeout must be greater than zero"
            );
        }
    }

    @Override
    public CompletableFuture<R> execute(
            String idempotencyKey,
            T request) {
        CompletableFuture<R> result = new CompletableFuture<>();
        ScheduledFuture<?> timeoutTask;
        try {
            CompletableFuture<R> future = service.execute(idempotencyKey, request);
            if (future == null) {
                result.completeExceptionally(
                    new IllegalStateException("Service returned null future")
                );
                return result;
            }
            timeoutTask = scheduler.schedule(() -> {
                if (!result.isDone()) {
                    result.completeExceptionally(new TimeoutException("Timeout"));
                }
            }, timeout.toMillis(), TimeUnit.MILLISECONDS);

            future.whenComplete((value, error) -> {
                if (error != null){
                    result.completeExceptionally(error); 
                } else {
                    result.complete(value);       
                }
                timeoutTask.cancel(false);

            });
            
            return result;
        } catch(Exception ex){
            result.completeExceptionally(ex);     
        }
        return result;
    }
}
